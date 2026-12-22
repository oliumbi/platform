package ch.oliumbi.platform.jublawoma.events;

import ch.oliumbi.platform.jublawoma.home.HomeResponse;
import ch.oliumbi.platform.jublawoma.home.HomeService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/jublawoma")
public class EventsController {

    private final EventsService events;
    private final HomeService home;

    public EventsController(EventsService events, HomeService home) {
        this.events = events;
        this.home = home;
    }

    @GetMapping("/events")
    public EventsResponse events(@RequestParam(defaultValue = "0") int page) {
        return events.page(page);
    }

    @GetMapping("/home")
    public HomeResponse home() {
        return home.home();
    }
}
