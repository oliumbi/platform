package ch.oliumbi.platform.jublawoma.stories;

import ch.oliumbi.platform.assets.api.ImageSummary;
import java.util.List;

public record StoryDetail(
        String id,
        String slug,
        String title,
        String description,
        String publishedOn,
        ImageSummary image,
        String body,
        String author,
        List<ImageSummary> gallery) {
}
