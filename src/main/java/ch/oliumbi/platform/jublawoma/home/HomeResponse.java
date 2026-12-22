package ch.oliumbi.platform.jublawoma.home;

import ch.oliumbi.platform.jublawoma.events.EventSummary;
import ch.oliumbi.platform.jublawoma.promotions.PromotionSummary;
import java.util.List;

public record HomeResponse(EventSummary nextEvent, List<PromotionSummary> promotions) {
}
