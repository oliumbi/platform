package ch.oliumbi.platform.jublawoma.api;

import java.util.List;

public record HomeResponse(EventSummary nextEvent, List<PromotionSummary> promotions) {
}
