package ch.oliumbi.platform.messaging.processing;

import ch.oliumbi.platform.messaging.data.MessageAttemptEntity;
import ch.oliumbi.platform.messaging.data.MessageAttemptRepository;
import ch.oliumbi.platform.messaging.data.MessageEntity;
import ch.oliumbi.platform.messaging.data.MessageRepository;
import ch.oliumbi.platform.messaging.domain.AttemptOutcome;
import ch.oliumbi.platform.messaging.domain.DeliveryClaim;
import ch.oliumbi.platform.messaging.domain.DeliveryResult;
import ch.oliumbi.platform.messaging.domain.DeliveryState;
import ch.oliumbi.platform.messaging.domain.DeliveryStateMachine;
import ch.oliumbi.platform.messaging.domain.FailureDetail;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Applies state-machine decisions and attempt history in one transaction.
 * The message row lock serializes claim, recovery and completion; SMTP runs outside this boundary.
 */
@Service
public class DeliveryStore {

    private static final Logger log = LoggerFactory.getLogger(DeliveryStore.class);

    public sealed interface ClaimResult {
        record Empty() implements ClaimResult {}

        record Closed() implements ClaimResult {}

        record Deferred() implements ClaimResult {}

        record Claimed(DeliveryClaim claim) implements ClaimResult {}
    }

    private final MessageRepository messages;
    private final MessageAttemptRepository attempts;
    private final DeliveryStateMachine stateMachine;
    private final Clock clock;

    public DeliveryStore(
            MessageRepository messages,
            MessageAttemptRepository attempts,
            DeliveryStateMachine stateMachine,
            @Qualifier("messagingClock") Clock clock) {
        this.messages = messages;
        this.attempts = attempts;
        this.stateMachine = stateMachine;
        this.clock = clock;
    }

    @Transactional
    public ClaimResult claim(Set<UUID> skipped) {
        var now = clock.instant();

        var candidate = messages.findNext(now, now.minus(stateMachine.leaseDuration()), skipList(skipped));
        if (candidate.isEmpty()) {
            return new ClaimResult.Empty();
        }

        var message = candidate.get();
        try {
            return switch (stateMachine.claim(message.state(), now)) {
                case DeliveryStateMachine.ClaimDecision.Idle ignored -> new ClaimResult.Empty();
                case DeliveryStateMachine.ClaimDecision.Start start -> start(message, start.next(), now);
                case DeliveryStateMachine.ClaimDecision.Recover recover -> {
                    abandon(message, now);
                    message.apply(recover.next());
                    yield new ClaimResult.Deferred();
                }
                case DeliveryStateMachine.ClaimDecision.Exhausted exhausted -> {
                    if (message.state() instanceof DeliveryState.Processing) {
                        abandon(message, now);
                    }
                    message.apply(exhausted.next());
                    log.warn("Message {} exhausted its attempts", message.getId());
                    yield new ClaimResult.Closed();
                }
            };
        } catch (RuntimeException exception) {
            // The row is recorded in the run-scoped skip list before the transaction rolls back,
            // so one poisoned row cannot starve the rest of the batch; it retries on a later run.
            skipped.add(message.getId());
            throw exception;
        }
    }

    @Transactional
    public void complete(DeliveryClaim claim, DeliveryResult result) {
        var message = messages.findLockedById(claim.messageId())
                .orElseThrow(() -> new IllegalStateException("message " + claim.messageId() + " not found"));
        var now = clock.instant();

        switch (stateMachine.complete(message.state(), claim.attempt(), result, now)) {
            case DeliveryStateMachine.CompletionDecision.Stale ignored ->
                log.warn("Ignored stale completion for message {} attempt {}", claim.messageId(), claim.attempt());
            case DeliveryStateMachine.CompletionDecision.Accepted accepted -> {
                var attempt = attempts.findByMessageIdAndAttemptNumber(claim.messageId(), claim.attempt())
                        .orElseThrow(() -> new IllegalStateException(
                                "message/attempt " + claim.messageId() + "/" + claim.attempt() + " not found"));
                attempt.finish(accepted.outcome(), accepted.detail(), now);
                message.apply(accepted.next());
                accepted.detail()
                        .ifPresent(detail -> log.warn(
                                "Message {} attempt {}: {} ({})",
                                claim.messageId(),
                                claim.attempt(),
                                detail.code(),
                                accepted.outcome()));
            }
        }
    }

    private ClaimResult.Claimed start(MessageEntity message, DeliveryState.Processing next, Instant now) {
        message.apply(next);
        attempts.save(new MessageAttemptEntity(message.getId(), next.attempts(), now));
        return new ClaimResult.Claimed(message.claim());
    }

    private void abandon(MessageEntity message, Instant now) {
        var attempt = attempts.findByMessageIdAndAttemptNumber(message.getId(), message.getAttemptCount())
                .orElseThrow(() -> new IllegalStateException(
                        "message/attempt " + message.getId() + "/" + message.getAttemptCount() + " not found"));

        attempt.finish(AttemptOutcome.ABANDONED, Optional.of(FailureDetail.abandoned()), now);
        log.warn("Message {} attempt {} abandoned", message.getId(), message.getAttemptCount());
    }

    private static String skipList(Set<UUID> skipped) {
        return skipped.stream().map(UUID::toString).collect(Collectors.joining(","));
    }
}
