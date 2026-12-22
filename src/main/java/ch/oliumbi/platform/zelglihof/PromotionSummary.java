package ch.oliumbi.platform.zelglihof;

import ch.oliumbi.platform.assets.ImageSummary;

import java.time.Instant;

public record PromotionSummary(
        java.util.UUID id,
        String title,
        String description,
        String link,
        Instant startsAt,
        Instant endsAt,
        ImageSummary image) {
}
