package ch.oliumbi.platform.messaging.processing;

import ch.oliumbi.platform.messaging.config.WorkerProperties;
import ch.oliumbi.platform.messaging.delivery.EmailDelivery;
import ch.oliumbi.platform.messaging.intake.MessageIntakeService;
import java.util.HashSet;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class MessageWorker {

    private static final Logger log = LoggerFactory.getLogger(MessageWorker.class);

    private final MessageIntakeService intake;
    private final DeliveryStore store;
    private final EmailDelivery delivery;
    private final int batchSize;

    public MessageWorker(
            MessageIntakeService intake, DeliveryStore store, EmailDelivery delivery, WorkerProperties properties) {
        this.intake = intake;
        this.store = store;
        this.delivery = delivery;
        this.batchSize = properties.batchSize();
    }

    @Scheduled(
            fixedDelayString = "${messaging.worker.accept-poll-delay-ms:1000}",
            initialDelayString = "${messaging.worker.initial-delay-ms:30000}")
    public void accept() {
        var skipped = new HashSet<UUID>();
        for (int count = 0; count < batchSize; count++) {
            try {
                if (!intake.acceptNext(skipped)) {
                    return;
                }
            } catch (RuntimeException exception) {
                log.error("Intake request failed; continuing with the next queued row", exception);
            }
        }
    }

    @Scheduled(
            fixedDelayString = "${messaging.worker.deliver-poll-delay-ms:1000}",
            initialDelayString = "${messaging.worker.initial-delay-ms:30000}")
    public void deliver() {
        var skipped = new HashSet<UUID>();
        for (int count = 0; count < batchSize; count++) {
            DeliveryStore.ClaimResult result;
            try {
                result = store.claim(skipped);
            } catch (RuntimeException exception) {
                log.error("Claim failed; continuing with the next message", exception);
                continue;
            }
            switch (result) {
                case DeliveryStore.ClaimResult.Empty ignored -> {
                    return;
                }
                case DeliveryStore.ClaimResult.Closed ignored -> {
                    // Continue after exhausting a stale message.
                }
                case DeliveryStore.ClaimResult.Deferred ignored -> {
                    // Continue; the recovered retry is scheduled with backoff.
                }
                case DeliveryStore.ClaimResult.Claimed claimed -> {
                    // Claim commits before SMTP; completion uses a separate transaction.
                    try {
                        var outcome = delivery.send(claimed.claim());
                        store.complete(claimed.claim(), outcome);
                    } catch (RuntimeException exception) {
                        skipped.add(claimed.claim().messageId());
                        log.error(
                                "Delivery of message {} failed; continuing with the next message",
                                claimed.claim().messageId(),
                                exception);
                    }
                }
            }
        }
    }
}
