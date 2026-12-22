package ch.oliumbi.platform.jublawoma.events;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/jublawoma")
public class EventsController {

    private final EventsService events;

    public EventsController(EventsService events) {
        this.events = events;
    }

    @GetMapping("/events")
    public EventsResponse events(@RequestParam(defaultValue = "0") int page) {
        return events.page(page);
    }
}
