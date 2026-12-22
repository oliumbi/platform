package ch.oliumbi.platform.jublawoma.home;

import ch.oliumbi.platform.jublawoma.events.EventsService;
import ch.oliumbi.platform.jublawoma.promotions.PromotionsService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HomeService {

    private final EventsService events;
    private final PromotionsService promotions;

    public HomeService(EventsService events, PromotionsService promotions) {
        this.events = events;
        this.promotions = promotions;
    }

    @Transactional(readOnly = true)
    public HomeResponse home() {
        return new HomeResponse(events.next(), promotions.current());
    }
}
