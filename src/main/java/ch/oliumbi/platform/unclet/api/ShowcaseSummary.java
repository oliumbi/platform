package ch.oliumbi.platform.unclet.api;

import ch.oliumbi.platform.assets.ImageSummary;

public record ShowcaseSummary(String id, String slug, String title, String excerpt, String location, int guestCount, ImageSummary image) {
}
