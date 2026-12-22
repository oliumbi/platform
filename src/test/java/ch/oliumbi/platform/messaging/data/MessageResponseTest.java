package ch.oliumbi.platform.messaging.data;

import static org.assertj.core.api.Assertions.assertThat;

import ch.oliumbi.platform.messaging.api.EmailMessage;
import ch.oliumbi.platform.messaging.domain.DeliveryState;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MessageResponseTest {

    private static final Instant QUEUED_AT = Instant.parse("2026-10-25T09:00:00Z");
    private static final Instant NOW = Instant.parse("2026-10-25T10:00:00Z");

    @Test
    void listViewExposesSenderAndLeaseTimestamp() {
        var queued = new QueueMessageEntity(
                UUID.fromString("11111111-2222-3333-4444-555555555555"),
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

        var response = MessageResponse.fromMessage(message);

        assertThat(response.sender()).isEqualTo("hof@zelglihof.ch");
        assertThat(response.lockedAt()).isEqualTo(NOW);
        assertThat(response.status()).isEqualTo("processing");
        assertThat(response.mailbox()).isEqualTo("default");
    }
}
