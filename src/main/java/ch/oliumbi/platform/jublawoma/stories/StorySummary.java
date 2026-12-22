package ch.oliumbi.platform.jublawoma.stories;

import ch.oliumbi.platform.assets.api.ImageSummary;

public record StorySummary(
        String id, String slug, String title, String description, String publishedOn, ImageSummary image) {}
