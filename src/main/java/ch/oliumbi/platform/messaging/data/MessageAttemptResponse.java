package ch.oliumbi.platform.messaging.data;

import ch.oliumbi.platform.messaging.domain.FailureDetail;
import java.time.Instant;
import java.util.Locale;

public record MessageAttemptResponse(
        int attemptNumber,
        String outcome,
        FailureDetail detail,
        Instant startedAt,
        Instant finishedAt,
        Instant createdAt,
        Instant updatedAt) {

    public static MessageAttemptResponse fromAttempt(MessageAttemptEntity attempt) {
        return new MessageAttemptResponse(
                attempt.getAttemptNumber(),
                attempt.getOutcome() == null
                        ? null
                        : attempt.getOutcome().name().toLowerCase(Locale.ROOT),
                attempt.getDetail(),
                attempt.getStartedAt(),
                attempt.getFinishedAt(),
                attempt.getCreatedAt(),
                attempt.getUpdatedAt());
    }
}
