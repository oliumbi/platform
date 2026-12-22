package ch.oliumbi.platform.jublawoma.api;

import ch.oliumbi.platform.assets.ImageSummary;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "JublawomaPromotionSummary")
public record PromotionSummary(String id, String title, String description, String link, ImageSummary image) {
}
