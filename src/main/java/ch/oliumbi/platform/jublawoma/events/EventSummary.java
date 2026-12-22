package ch.oliumbi.platform.jublawoma.events;

import ch.oliumbi.platform.assets.api.ImageSummary;

public record EventSummary(
        String id, String title, String startsOn, String endsOn, String location, ImageSummary image) {}
