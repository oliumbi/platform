package ch.oliumbi.platform.zelglihof.newsletter.subscriber;

import java.time.Instant;
import java.util.UUID;

public record SubscriberResponse(
        UUID id,
        String email,
        String status,
        Instant requestedAt,
        Instant confirmedAt,
        Instant unsubscribedAt,
        Instant createdAt,
        Instant updatedAt) {

    public static SubscriberResponse from(SubscriberRepository.SubscriberRow row) {
        return new SubscriberResponse(
                row.id(),
                row.email(),
                row.status(),
                row.requestedAt(),
                row.confirmedAt(),
                row.unsubscribedAt(),
                row.createdAt(),
                row.updatedAt());
    }
}
