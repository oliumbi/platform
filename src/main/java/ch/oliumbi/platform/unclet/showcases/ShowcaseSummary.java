package ch.oliumbi.platform.unclet.showcases;

import ch.oliumbi.platform.assets.api.ImageSummary;

public record ShowcaseSummary(
        String id, String slug, String title, String excerpt, String location, int guestCount, ImageSummary image) {}
