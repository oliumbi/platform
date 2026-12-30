package ch.oliumbi.platform.jublawoma.events;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.shared.studio.DatabaseClock;
import ch.oliumbi.platform.shared.web.ApiException;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventsService {

    private static final int PAGE_SIZE = 30;

    private final EventRepository events;
    private final AssetsService assets;
    private final DatabaseClock clock;

    public EventsService(EventRepository events, AssetsService assets, DatabaseClock clock) {
        this.events = events;
        this.assets = assets;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public EventsResponse page(int page) {
        if (page < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", "page must not be negative");
        }
        var result = events.findByEndsOnGreaterThanEqual(
                clock.currentDate(), PageRequest.of(page, PAGE_SIZE, Sort.by("startsOn", "id")));
        var images = assets.publicImages(result.getContent().stream()
                .map(EventEntity::getImageId)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet()));
        var items = result.getContent().stream()
                .map(event -> summary(event, assets.find(images, event.getImageId())))
                .toList();
        return new EventsResponse(items, result.hasNext() ? result.getNumber() + 1 : null);
    }

    @Transactional(readOnly = true)
    public EventSummary next() {
        var result = events.findByEndsOnGreaterThanEqual(
                clock.currentDate(), PageRequest.of(0, 1, Sort.by("startsOn", "id")));
        if (result.isEmpty()) {
            return null;
        }
        var event = result.getContent().getFirst();
        var images = assets.publicImages(java.util.Collections.singletonList(event.getImageId()));
        return summary(event, assets.find(images, event.getImageId()));
    }

    private static EventSummary summary(EventEntity event, ch.oliumbi.platform.assets.api.ImageSummary image) {
        return new EventSummary(
                event.getId().toString(),
                event.getName(),
                event.getStartsOn().toString(),
                event.getEndsOn().toString(),
                event.getLocation(),
                image);
    }
}
