package ch.oliumbi.platform.jublawoma.api;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
public class EventsService {

    private static final int PAGE_SIZE = 30;

    private final EventRepository events;

    public EventsService(EventRepository events) {
        this.events = events;
    }

    @Transactional(readOnly = true)
    public EventsResponse page(int page) {
        var result = events.findByEndsOnGreaterThanEqual(
                LocalDate.now(),
                PageRequest.of(page, PAGE_SIZE, Sort.by("startsOn", "id")));
        var items = result.getContent().stream()
                .map(EventsService::summary)
                .toList();
        return new EventsResponse(items, result.hasNext() ? result.getNumber() + 1 : null);
    }

    private static EventSummary summary(EventEntity event) {
        return new EventSummary(
                event.getId().toString(),
                event.getName(),
                event.getStartsOn().toString(),
                event.getEndsOn().toString(),
                event.getLocation());
    }
}
