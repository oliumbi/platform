package ch.oliumbi.platform.jublawoma.api;

import ch.oliumbi.platform.assets.ImageSummary;

public record StorySummary(String id, String slug, String title, String description, String publishedOn, ImageSummary image) {
}
