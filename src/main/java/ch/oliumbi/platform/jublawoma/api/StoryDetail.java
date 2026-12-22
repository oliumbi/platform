package ch.oliumbi.platform.jublawoma.api;

import ch.oliumbi.platform.assets.ImageSummary;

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
