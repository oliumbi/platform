package ch.oliumbi.platform.messaging.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.oliumbi.platform.messaging.api.EmailMessage;
import ch.oliumbi.platform.messaging.domain.DeliveryState;
import ch.oliumbi.platform.messaging.domain.MessageStatus;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class MessageEntityTest {

    private static final Instant QUEUED_AT = Instant.parse("2026-10-25T09:00:00Z");
    private static final Instant NOW = Instant.parse("2026-10-25T10:00:00Z");
    private static final UUID QUEUE_ID = UUID.fromString("11111111-2222-3333-4444-555555555555");

    private QueueMessageEntity queued() {
        return new QueueMessageEntity(
                QUEUE_ID,
                new EmailMessage(
                        "zelglihof",
                        "hof@zelglihof.ch",
                        "visitor@example.com",
                        "visitor@example.com",
                        "Neue Hofanfrage",
                        "details",
                        "<p>details</p>",
                        "zelglihof-newsletter",
                        UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee"),
                        "https://zelglihof.example/unsubscribe"),
                QUEUED_AT);
    }

    @Test
    void queuedMessageStartsPendingAndIsNotClaimable() {
        var message = new MessageEntity(queued(), new DeliveryState.Pending(0, QUEUED_AT));
        ReflectionTestUtils.setField(message, "createdAt", QUEUED_AT);
        ReflectionTestUtils.setField(message, "updatedAt", NOW);

        assertThat(message.getQueueId()).isEqualTo(QUEUE_ID);
        assertThat(message.getSite()).isEqualTo("zelglihof");
        assertThat(message.getType()).isEqualTo("email");
        assertThat(message.getRecipient()).isEqualTo("visitor@example.com");
        assertThat(message.getReplyTo()).isEqualTo("visitor@example.com");
        assertThat(message.getSubject()).isEqualTo("Neue Hofanfrage");
        assertThat(message.getText()).isEqualTo("details");
        assertThat(message.getHtml()).isEqualTo("<p>details</p>");
        assertThat(message.getMailbox()).isEqualTo("zelglihof-newsletter");
        assertThat(message.getListUnsubscribe()).isEqualTo("https://zelglihof.example/unsubscribe");
        assertThat(message.getCorrelationId()).isEqualTo(UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee"));
        assertThat(message.getRequestedAt()).isEqualTo(QUEUED_AT);
        assertThat(message.getAvailableAt()).isEqualTo(QUEUED_AT);
        assertThat(message.getCreatedAt()).isEqualTo(QUEUED_AT);
        assertThat(message.getUpdatedAt()).isEqualTo(NOW);
        assertThat(message.getStatus()).isEqualTo(MessageStatus.PENDING);
        assertThat(message.getAttemptCount()).isZero();
        assertThat(message.state()).isEqualTo(new DeliveryState.Pending(0, QUEUED_AT));
        assertThatThrownBy(message::claim).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void applyKeepsExactlyOneLifecycleTimestamp() {
        var message = new MessageEntity(queued(), new DeliveryState.Pending(0, QUEUED_AT));

        message.apply(new DeliveryState.Processing(1, NOW));
        assertThat(message.getStatus()).isEqualTo(MessageStatus.PROCESSING);
        assertThat(message.getAttemptCount()).isEqualTo(1);
        assertThat(message.getLockedAt()).isEqualTo(NOW);
        assertThat(message.getAvailableAt()).isNull();
        assertThat(message.getFinishedAt()).isNull();

        message.apply(new DeliveryState.Sent(1, NOW.plusSeconds(5)));
        assertThat(message.getStatus()).isEqualTo(MessageStatus.SENT);
        assertThat(message.getFinishedAt()).isEqualTo(NOW.plusSeconds(5));
        assertThat(message.getLockedAt()).isNull();
    }

    @Test
    void claimCarriesTheEnvelopeOfTheQueuedMessage() {
        var message = new MessageEntity(queued(), new DeliveryState.Pending(0, QUEUED_AT));
        var messageId = UUID.randomUUID();
        ReflectionTestUtils.setField(message, "id", messageId);
        message.apply(new DeliveryState.Processing(1, NOW));

        var claim = message.claim();

        assertThat(claim.messageId()).isEqualTo(messageId);
        assertThat(claim.correlationId()).isEqualTo(UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee"));
        assertThat(claim.attempt()).isEqualTo(1);
        assertThat(claim.site()).isEqualTo("zelglihof");
        assertThat(claim.type()).isEqualTo("email");
        assertThat(claim.sender()).isEqualTo("hof@zelglihof.ch");
        assertThat(claim.recipient()).isEqualTo("visitor@example.com");
        assertThat(claim.replyTo()).isEqualTo("visitor@example.com");
        assertThat(claim.subject()).isEqualTo("Neue Hofanfrage");
        assertThat(claim.text()).isEqualTo("details");
        assertThat(claim.html()).isEqualTo("<p>details</p>");
        assertThat(claim.mailbox()).isEqualTo("zelglihof-newsletter");
        assertThat(claim.listUnsubscribe()).isEqualTo("https://zelglihof.example/unsubscribe");
    }

    @Test
    void claimWithoutReplyToCarriesNull() {
        var queued = new QueueMessageEntity(
                QUEUE_ID,
                new EmailMessage(
                        "zelglihof",
                        "hof@zelglihof.ch",
                        "visitor@example.com",
                        null,
                        "Neue Hofanfrage",
                        "details",
                        null,
                        "default",
                        null),
                QUEUED_AT);
        var message = new MessageEntity(queued, new DeliveryState.Pending(0, QUEUED_AT));
        message.apply(new DeliveryState.Processing(1, NOW));

        assertThat(message.claim().replyTo()).isNull();
        assertThat(message.claim().listUnsubscribe()).isNull();
    }
}
