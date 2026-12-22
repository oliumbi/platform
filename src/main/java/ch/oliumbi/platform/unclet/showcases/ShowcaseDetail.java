package ch.oliumbi.platform.unclet.showcases;

import ch.oliumbi.platform.assets.api.ImageSummary;
import java.util.List;

public record ShowcaseDetail(
        String id,
        String slug,
        String title,
        String body,
        String location,
        int guestCount,
        ImageSummary image,
        String publishedOn,
        List<ImageSummary> gallery) {
}
