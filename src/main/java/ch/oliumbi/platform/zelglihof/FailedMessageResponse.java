package ch.oliumbi.platform.zelglihof;

import java.time.Instant;
import java.util.UUID;

public record FailedMessageResponse(
        UUID id,
        String recipient,
        String subject,
        int attemptCount,
        Instant finishedAt) {
}
