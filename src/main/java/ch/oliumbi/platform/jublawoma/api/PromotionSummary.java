package ch.oliumbi.platform.jublawoma.api;

import ch.oliumbi.platform.assets.ImageSummary;

public record PromotionSummary(String id, String title, String description, String link, ImageSummary image) {
}
