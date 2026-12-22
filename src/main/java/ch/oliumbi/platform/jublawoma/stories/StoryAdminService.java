package ch.oliumbi.platform.jublawoma.stories;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.jublawoma.admin.JublawomaAdminSupport;
import ch.oliumbi.platform.jublawoma.stories.StoryModels.StoryInput;
import ch.oliumbi.platform.jublawoma.stories.StoryModels.StoryResponse;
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
public class StoryAdminService {

    private static final String SITE = "jublawoma";
    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "created_at",
            "updatedAt", "updated_at",
            "title", "title",
            "slug", "slug",
            "author", "author",
            "publishedOn", "published_on",
            "id", "id");
    private static final String COLUMNS = """
            id, slug, title, description, author, image_id, body, published, published_on, created_at, updated_at
            """;

    private final JdbcTemplate jdbc;
    private final AssetsService images;

    public StoryAdminService(JdbcTemplate jdbc, AssetsService images) {
        this.jdbc = jdbc;
        this.images = images;
    }

    @Transactional(readOnly = true)
    public PagedModel<StoryResponse> list(String page, String size, String search, String sort) {
        var spec = JublawomaAdminSupport.page(page, size, search, sort, SORTS, "createdAt", true, "id ASC");
        var where = spec.search().isEmpty() ? "" : " WHERE title ILIKE ? ESCAPE '\\'";
        var params = new ArrayList<Object>();
        if (!spec.search().isEmpty()) {
            params.add(JublawomaAdminSupport.likePattern(spec.search()));
        }
        var total = jdbc.queryForObject(
                "SELECT count(*) FROM jublawoma.story" + where, Long.class, params.toArray());
        params.add(spec.size());
        params.add(spec.page() * spec.size());
        var items = jdbc.query(
                "SELECT " + COLUMNS + " FROM jublawoma.story" + where
                        + " ORDER BY " + spec.orderBy() + " LIMIT ? OFFSET ?",
                StoryAdminService::map, params.toArray());
        return JublawomaAdminSupport.paged(items, spec, total == null ? 0 : total);
    }

    @Transactional(readOnly = true)
    public StoryResponse get(UUID id) {
        return find(id).orElseThrow(() -> JublawomaAdminSupport.notFound("Story not found"));
    }

    @Transactional
    public StoryResponse create(StoryInput input) {
        var values = validated(input);
        var id = UUID.randomUUID();
        var now = JublawomaAdminSupport.now();
        try {
            jdbc.update("""
                    INSERT INTO jublawoma.story (
                        id, slug, title, description, author, image_id, body, published, published_on,
                        created_at, updated_at
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    id, values.slug, values.title, values.description, values.author, values.imageId,
                    values.body, values.published, values.publishedOn, now, now);
        } catch (DataIntegrityViolationException exception) {
            JublawomaAdminSupport.translateIntegrity(exception);
        }
        return get(id);
    }

    @Transactional
    public StoryResponse update(UUID id, StoryInput input, String expectedUpdatedAt) {
        var values = validated(input);
        var expected = JublawomaAdminSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        int updated;
        try {
            updated = jdbc.update("""
                    UPDATE jublawoma.story
                    SET slug = ?, title = ?, description = ?, author = ?, image_id = ?, body = ?,
                        published = ?, published_on = ?, updated_at = ?
                    WHERE id = ? AND updated_at = ?
                    """,
                    values.slug, values.title, values.description, values.author, values.imageId,
                    values.body, values.published, values.publishedOn, JublawomaAdminSupport.now(), id, expected);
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
        if (jdbc.update("DELETE FROM jublawoma.story WHERE id = ?", id) == 0) {
            throw JublawomaAdminSupport.notFound("Story not found");
        }
    }

    private Validated validated(StoryInput input) {
        var publishedOn = JublawomaAdminSupport.parseOptionalDate(input.publishedOn(), "publishedOn");
        var published = Boolean.TRUE.equals(input.published());
        JublawomaAdminSupport.requirePublication(published, publishedOn);
        var imageId = JublawomaAdminSupport.parseOptionalUuid(input.imageId(), "imageId");
        if (imageId != null) {
            images.requireImage(imageId, SITE);
        }
        return new Validated(input.slug(), input.title(), input.description(), input.author(), imageId,
                input.body(), published, publishedOn);
    }

    private RuntimeException miss(UUID id) {
        if (find(id).isEmpty()) {
            return JublawomaAdminSupport.notFound("Story not found");
        }
        return JublawomaAdminSupport.conflict();
    }

    private java.util.Optional<StoryResponse> find(UUID id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM jublawoma.story WHERE id = ?",
                StoryAdminService::map, id).stream().findFirst();
    }

    private static StoryResponse map(ResultSet resultSet, int row) throws SQLException {
        var imageId = resultSet.getObject("image_id", UUID.class);
        var publishedOn = resultSet.getObject("published_on", LocalDate.class);
        return new StoryResponse(
                resultSet.getObject("id", UUID.class).toString(),
                resultSet.getString("slug"),
                resultSet.getString("title"),
                resultSet.getString("description"),
                resultSet.getString("author"),
                imageId == null ? null : imageId.toString(),
                resultSet.getString("body"),
                resultSet.getBoolean("published"),
                JublawomaAdminSupport.date(publishedOn),
                JublawomaAdminSupport.timestamp(resultSet.getObject("created_at", OffsetDateTime.class)),
                JublawomaAdminSupport.timestamp(resultSet.getObject("updated_at", OffsetDateTime.class)));
    }

    private record Validated(
            String slug,
            String title,
            String description,
            String author,
            UUID imageId,
            String body,
            boolean published,
            LocalDate publishedOn) {
    }
}
