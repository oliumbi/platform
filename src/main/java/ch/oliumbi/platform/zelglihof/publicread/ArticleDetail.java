package ch.oliumbi.platform.zelglihof.publicread;

import ch.oliumbi.platform.assets.api.ImageSummary;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ArticleDetail(
        UUID id,
        String slug,
        String title,
        String description,
        LocalDate publishedOn,
        ImageSummary image,
        String body,
        List<ArticleGalleryItem> gallery) {
}
