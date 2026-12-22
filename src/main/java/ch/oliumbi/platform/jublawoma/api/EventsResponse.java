package ch.oliumbi.platform.jublawoma.api;

import java.util.List;

public record EventsResponse(List<EventSummary> items, Integer nextPage) {

    public static EventsResponse empty() {
        return new EventsResponse(List.of(), null);
    }
}
