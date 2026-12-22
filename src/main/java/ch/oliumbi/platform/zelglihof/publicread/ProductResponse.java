package ch.oliumbi.platform.zelglihof.publicread;

import ch.oliumbi.platform.assets.api.ImageSummary;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

@Schema(name = "ZelglihofPublicProductResponse")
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
