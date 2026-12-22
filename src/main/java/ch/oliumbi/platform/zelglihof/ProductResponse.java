package ch.oliumbi.platform.zelglihof;

import ch.oliumbi.platform.assets.ImageSummary;

import java.time.Instant;
import java.util.List;

public record ProductResponse(
        java.util.UUID id,
        String name,
        String description,
        String body,
        boolean visible,
        boolean reservable,
        Instant startsAt,
        Instant endsAt,
        Instant createdAt,
        Instant updatedAt,
        ImageSummary image,
        ProductAvailability availability,
        List<VariantResponse> variants) {
}
