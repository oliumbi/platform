package ch.oliumbi.platform.zelglihof.publicread;

import ch.oliumbi.platform.assets.api.ImageSummary;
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
