package ch.oliumbi.platform.jublawoma.api;

import ch.oliumbi.platform.assets.ImageSummary;

public record EventSummary(String id, String title, String startsOn, String endsOn, String location, ImageSummary image) {
}
