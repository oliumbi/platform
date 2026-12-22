package ch.oliumbi.platform.jublawoma.events;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.jublawoma.admin.JublawomaAdminSupport;
import ch.oliumbi.platform.jublawoma.events.EventModels.EventInput;
import ch.oliumbi.platform.jublawoma.events.EventModels.EventResponse;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.web.PagedModel;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventAdminService {

    private static final String SITE = "jublawoma";
    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "created_at",
            "updatedAt", "updated_at",
            "name", "name",
            "location", "location",
            "startsOn", "starts_on",
            "endsOn", "ends_on",
            "id", "id");
    private static final String COLUMNS = """
            id, name, description, location, image_id, starts_on, ends_on, created_at, updated_at
            """;

    private final JdbcTemplate jdbc;
    private final AssetsService images;

    public EventAdminService(JdbcTemplate jdbc, AssetsService images) {
        this.jdbc = jdbc;
        this.images = images;
    }

    @Transactional(readOnly = true)
    public PagedModel<EventResponse> list(String page, String size, String search, String sort) {
        var spec = JublawomaAdminSupport.page(page, size, search, sort, SORTS, "createdAt", true, "id ASC");
        var where = spec.search().isEmpty() ? "" : " WHERE name ILIKE ? ESCAPE '\\'";
        var params = new ArrayList<Object>();
        if (!spec.search().isEmpty()) {
            params.add(JublawomaAdminSupport.likePattern(spec.search()));
        }
        var total = jdbc.queryForObject(
                "SELECT count(*) FROM jublawoma.event" + where, Long.class, params.toArray());
        params.add(spec.size());
        params.add(spec.page() * spec.size());
        var items = jdbc.query(
                "SELECT " + COLUMNS + " FROM jublawoma.event" + where
                        + " ORDER BY " + spec.orderBy() + " LIMIT ? OFFSET ?",
                EventAdminService::map, params.toArray());
        return JublawomaAdminSupport.paged(items, spec, total == null ? 0 : total);
    }

    @Transactional(readOnly = true)
    public EventResponse get(UUID id) {
        return find(id).orElseThrow(() -> JublawomaAdminSupport.notFound("Event not found"));
    }

    @Transactional
    public EventResponse create(EventInput input) {
        var values = validated(input);
        var id = UUID.randomUUID();
        var now = JublawomaAdminSupport.now();
        try {
            jdbc.update("""
                    INSERT INTO jublawoma.event (
                        id, name, description, location, image_id, starts_on, ends_on, created_at, updated_at
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    id, values.name, values.description, values.location, values.imageId,
                    values.startsOn, values.endsOn, now, now);
        } catch (DataIntegrityViolationException exception) {
            JublawomaAdminSupport.translateIntegrity(exception);
        }
        return get(id);
    }

    @Transactional
    public EventResponse update(UUID id, EventInput input, String expectedUpdatedAt) {
        var values = validated(input);
        var expected = JublawomaAdminSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        int updated;
        try {
            updated = jdbc.update("""
                    UPDATE jublawoma.event
                    SET name = ?, description = ?, location = ?, image_id = ?, starts_on = ?, ends_on = ?, updated_at = ?
                    WHERE id = ? AND updated_at = ?
                    """,
                    values.name, values.description, values.location, values.imageId,
                    values.startsOn, values.endsOn, JublawomaAdminSupport.now(), id, expected);
        } catch (DataIntegrityViolationException exception) {
            JublawomaAdminSupport.translateIntegrity(exception);
            return null;
        }
        if (updated == 0) {
            throw miss(id);
        }
        return get(id);
    }

    @Transactional
    public void delete(UUID id) {
        if (jdbc.update("DELETE FROM jublawoma.event WHERE id = ?", id) == 0) {
            throw JublawomaAdminSupport.notFound("Event not found");
        }
    }

    private Validated validated(EventInput input) {
        var startsOn = JublawomaAdminSupport.parseDate(input.startsOn(), "startsOn");
        var endsOn = JublawomaAdminSupport.parseDate(input.endsOn(), "endsOn");
        JublawomaAdminSupport.requireDateRange(startsOn, endsOn);
        var imageId = JublawomaAdminSupport.parseOptionalUuid(input.imageId(), "imageId");
        if (imageId != null) {
            images.requireImage(imageId, SITE);
        }
        return new Validated(input.name(), input.description(), input.location(), imageId, startsOn, endsOn);
    }

    private RuntimeException miss(UUID id) {
        if (find(id).isEmpty()) {
            return JublawomaAdminSupport.notFound("Event not found");
        }
        return JublawomaAdminSupport.conflict();
    }

    private java.util.Optional<EventResponse> find(UUID id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM jublawoma.event WHERE id = ?",
                EventAdminService::map, id).stream().findFirst();
    }

    private static EventResponse map(ResultSet resultSet, int row) throws SQLException {
        var imageId = resultSet.getObject("image_id", UUID.class);
        var startsOn = resultSet.getObject("starts_on", LocalDate.class);
        var endsOn = resultSet.getObject("ends_on", LocalDate.class);
        return new EventResponse(
                resultSet.getObject("id", UUID.class).toString(),
                resultSet.getString("name"),
                resultSet.getString("description"),
                resultSet.getString("location"),
                imageId == null ? null : imageId.toString(),
                JublawomaAdminSupport.date(startsOn),
                JublawomaAdminSupport.date(endsOn),
                JublawomaAdminSupport.timestamp(resultSet.getObject("created_at", OffsetDateTime.class)),
                JublawomaAdminSupport.timestamp(resultSet.getObject("updated_at", OffsetDateTime.class)));
    }

    private record Validated(
            String name,
            String description,
            String location,
            UUID imageId,
            LocalDate startsOn,
            LocalDate endsOn) {
    }
}
