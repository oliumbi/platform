package ch.oliumbi.platform.jublawoma.events;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.jublawoma.events.EventModels.EventInput;
import ch.oliumbi.platform.jublawoma.events.EventModels.EventResponse;
import ch.oliumbi.platform.shared.studio.StudioSupport;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventStudioService {

    private static final String SITE = "jublawoma";
    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "createdAt",
            "updatedAt", "updatedAt",
            "name", "name",
            "location", "location",
            "startsOn", "startsOn",
            "endsOn", "endsOn",
            "id", "id");

    private final EventRepository events;
    private final AssetsService images;

    public EventStudioService(EventRepository events, AssetsService images) {
        this.events = events;
        this.images = images;
    }

    @Transactional(readOnly = true)
    public PagedModel<EventResponse> list(String page, String size, String search, String sort) {
        var term = StudioSupport.search(search);
        var pageable = StudioSupport.pageRequest(page, size, sort, SORTS, "createdAt", true, "id");
        var result = term.isEmpty()
                ? events.findAll(pageable)
                : events.searchByName(StudioSupport.likePattern(term), pageable);
        return new PagedModel<>(result.map(EventStudioService::toResponse));
    }

    @Transactional(readOnly = true)
    public EventResponse get(UUID id) {
        return toResponse(find(id));
    }

    @Transactional
    public EventResponse create(EventInput input) {
        var values = validated(input);
        var now = StudioSupport.now();
        var entity = new EventEntity(
                UUID.randomUUID(),
                values.name(),
                values.description(),
                values.location(),
                values.imageId(),
                values.startsOn(),
                values.endsOn(),
                now,
                now);
        persist(entity);
        return toResponse(entity);
    }

    @Transactional
    public EventResponse update(UUID id, EventInput input, String expectedUpdatedAt) {
        var values = validated(input);
        var expected = StudioSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        var entity = events.findLockedById(id).orElseThrow(() -> StudioSupport.notFound("Event not found"));
        if (!StudioSupport.sameInstant(entity.getUpdatedAt(), expected)) {
            throw StudioSupport.conflict();
        }
        entity.update(
                values.name(),
                values.description(),
                values.location(),
                values.imageId(),
                values.startsOn(),
                values.endsOn(),
                StudioSupport.nextTimestamp(entity.getUpdatedAt()));
        persist(entity);
        return toResponse(entity);
    }

    @Transactional
    public void delete(UUID id) {
        var entity = find(id);
        events.delete(entity);
        events.flush();
    }

    static Validated validate(EventInput input) {
        var startsOn = StudioSupport.parseDate(input.startsOn(), "startsOn");
        var endsOn = StudioSupport.parseDate(input.endsOn(), "endsOn");
        StudioSupport.requireDateRange(startsOn, endsOn);
        var imageId = StudioSupport.parseOptionalUuid(input.imageId(), "imageId");
        return new Validated(input.name(), input.description(), input.location(), imageId, startsOn, endsOn);
    }

    static EventResponse toResponse(EventEntity entity) {
        return new EventResponse(
                entity.getId().toString(),
                entity.getName(),
                entity.getDescription(),
                entity.getLocation(),
                StudioSupport.uuid(entity.getImageId()),
                StudioSupport.date(entity.getStartsOn()),
                StudioSupport.date(entity.getEndsOn()),
                StudioSupport.timestamp(entity.getCreatedAt()),
                StudioSupport.timestamp(entity.getUpdatedAt()));
    }

    private Validated validated(EventInput input) {
        var values = validate(input);
        if (values.imageId() != null) {
            images.requireImage(values.imageId(), SITE);
        }
        return values;
    }

    private EventEntity find(UUID id) {
        return events.findById(id).orElseThrow(() -> StudioSupport.notFound("Event not found"));
    }

    private void persist(EventEntity entity) {
        try {
            events.saveAndFlush(entity);
        } catch (DataIntegrityViolationException exception) {
            StudioSupport.translateIntegrity(exception);
        }
    }

    record Validated(
            String name, String description, String location, UUID imageId, LocalDate startsOn, LocalDate endsOn) {}
}
