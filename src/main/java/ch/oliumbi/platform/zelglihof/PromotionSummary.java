package ch.oliumbi.platform.zelglihof;

import ch.oliumbi.platform.assets.ImageSummary;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(name = "ZelglihofPromotionSummary")
public record PromotionSummary(
        java.util.UUID id,
        String title,
        String description,
        String link,
        Instant startsAt,
        Instant endsAt,
        ImageSummary image) {
}
