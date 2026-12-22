package ch.oliumbi.platform.unclet.showcases;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.unclet.admin.UncletAdminSupport;
import ch.oliumbi.platform.unclet.showcases.ShowcaseModels.ShowcaseInput;
import ch.oliumbi.platform.unclet.showcases.ShowcaseModels.ShowcaseResponse;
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
public class ShowcaseAdminService {

    private static final String SITE = "unclet";
    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "created_at",
            "updatedAt", "updated_at",
            "title", "title",
            "slug", "slug",
            "location", "location",
            "publishedOn", "published_on",
            "id", "id");
    private static final String COLUMNS = """
            id, slug, title, location, guest_count, image_id, published, published_on, body, created_at, updated_at
            """;

    private final JdbcTemplate jdbc;
    private final AssetsService images;

    public ShowcaseAdminService(JdbcTemplate jdbc, AssetsService images) {
        this.jdbc = jdbc;
        this.images = images;
    }

    @Transactional(readOnly = true)
    public PagedModel<ShowcaseResponse> list(String page, String size, String search, String sort) {
        var spec = UncletAdminSupport.page(page, size, search, sort, SORTS, "createdAt", true, "id ASC");
        var where = spec.search().isEmpty() ? "" : " WHERE title ILIKE ? ESCAPE '\\'";
        var params = new ArrayList<Object>();
        if (!spec.search().isEmpty()) {
            params.add(UncletAdminSupport.likePattern(spec.search()));
        }
        var total = jdbc.queryForObject(
                "SELECT count(*) FROM unclet.showcase" + where, Long.class, params.toArray());
        params.add(spec.size());
        params.add(spec.page() * spec.size());
        var items = jdbc.query(
                "SELECT " + COLUMNS + " FROM unclet.showcase" + where
                        + " ORDER BY " + spec.orderBy() + " LIMIT ? OFFSET ?",
                ShowcaseAdminService::map, params.toArray());
        return UncletAdminSupport.paged(items, spec, total == null ? 0 : total);
    }

    @Transactional(readOnly = true)
    public ShowcaseResponse get(UUID id) {
        return find(id).orElseThrow(() -> UncletAdminSupport.notFound("Showcase not found"));
    }

    @Transactional
    public ShowcaseResponse create(ShowcaseInput input) {
        var values = validated(input);
        var id = UUID.randomUUID();
        var now = UncletAdminSupport.now();
        try {
            jdbc.update("""
                    INSERT INTO unclet.showcase (
                        id, slug, title, location, guest_count, image_id, published, published_on, body,
                        created_at, updated_at
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    id, values.slug, values.title, values.location, values.guestCount, values.imageId,
                    values.published, values.publishedOn, values.body, now, now);
        } catch (DataIntegrityViolationException exception) {
            UncletAdminSupport.translateIntegrity(exception);
        }
        return get(id);
    }

    @Transactional
    public ShowcaseResponse update(UUID id, ShowcaseInput input, String expectedUpdatedAt) {
        var values = validated(input);
        var expected = UncletAdminSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        int updated;
        try {
            updated = jdbc.update("""
                    UPDATE unclet.showcase
                    SET slug = ?, title = ?, location = ?, guest_count = ?, image_id = ?, published = ?,
                        published_on = ?, body = ?, updated_at = ?
                    WHERE id = ? AND updated_at = ?
                    """,
                    values.slug, values.title, values.location, values.guestCount, values.imageId,
                    values.published, values.publishedOn, values.body, UncletAdminSupport.now(), id, expected);
        } catch (DataIntegrityViolationException exception) {
            UncletAdminSupport.translateIntegrity(exception);
            return null;
        }
        if (updated == 0) {
            throw miss(id);
        }
        return get(id);
    }

    @Transactional
    public void delete(UUID id) {
        if (jdbc.update("DELETE FROM unclet.showcase WHERE id = ?", id) == 0) {
            throw UncletAdminSupport.notFound("Showcase not found");
        }
    }

    private Validated validated(ShowcaseInput input) {
        var publishedOn = UncletAdminSupport.parseOptionalDate(input.publishedOn(), "publishedOn");
        var published = Boolean.TRUE.equals(input.published());
        UncletAdminSupport.requirePublication(published, publishedOn);
        var imageId = UncletAdminSupport.parseOptionalUuid(input.imageId(), "imageId");
        if (imageId != null) {
            images.requireImage(imageId, SITE);
        }
        return new Validated(input.slug(), input.title(), input.location(), input.guestCount(),
                imageId, published, publishedOn, input.body());
    }

    private RuntimeException miss(UUID id) {
        if (find(id).isEmpty()) {
            return UncletAdminSupport.notFound("Showcase not found");
        }
        return UncletAdminSupport.conflict();
    }

    private java.util.Optional<ShowcaseResponse> find(UUID id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM unclet.showcase WHERE id = ?",
                ShowcaseAdminService::map, id).stream().findFirst();
    }

    private static ShowcaseResponse map(ResultSet resultSet, int row) throws SQLException {
        var imageId = resultSet.getObject("image_id", UUID.class);
        var publishedOn = resultSet.getObject("published_on", LocalDate.class);
        return new ShowcaseResponse(
                resultSet.getObject("id", UUID.class).toString(),
                resultSet.getString("slug"),
                resultSet.getString("title"),
                resultSet.getString("location"),
                resultSet.getInt("guest_count"),
                imageId == null ? null : imageId.toString(),
                resultSet.getBoolean("published"),
                UncletAdminSupport.date(publishedOn),
                resultSet.getString("body"),
                UncletAdminSupport.timestamp(resultSet.getObject("created_at", OffsetDateTime.class)),
                UncletAdminSupport.timestamp(resultSet.getObject("updated_at", OffsetDateTime.class)));
    }

    private record Validated(
            String slug,
            String title,
            String location,
            int guestCount,
            UUID imageId,
            boolean published,
            LocalDate publishedOn,
            String body) {
    }
}
