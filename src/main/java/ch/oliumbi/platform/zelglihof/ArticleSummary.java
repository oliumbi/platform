package ch.oliumbi.platform.zelglihof;

import ch.oliumbi.platform.assets.ImageSummary;

import java.time.LocalDate;
import java.util.UUID;

public record ArticleSummary(
        UUID id,
        String slug,
        String title,
        String description,
        LocalDate publishedOn,
        ImageSummary image) {
}
