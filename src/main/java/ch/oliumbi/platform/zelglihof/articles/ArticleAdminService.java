package ch.oliumbi.platform.zelglihof.articles;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.zelglihof.admin.ZelglihofAdminSupport;
import ch.oliumbi.platform.zelglihof.articles.ArticleAdminModels.ArticleInput;
import ch.oliumbi.platform.zelglihof.articles.ArticleAdminModels.ArticleResponse;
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
public class ArticleAdminService {

    private static final String SITE = "zelglihof";
    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "created_at",
            "updatedAt", "updated_at",
            "slug", "slug",
            "title", "title",
            "published", "published",
            "publishedOn", "published_on",
            "id", "id");
    private static final String COLUMNS = """
            id, slug, title, description, image_id, body, published, published_on, created_at, updated_at
            """;

    private final JdbcTemplate jdbc;
    private final AssetsService images;

    public ArticleAdminService(JdbcTemplate jdbc, AssetsService images) {
        this.jdbc = jdbc;
        this.images = images;
    }

    @Transactional(readOnly = true)
    public PagedModel<ArticleResponse> list(String page, String size, String search, String sort) {
        var spec = ZelglihofAdminSupport.page(page, size, search, sort, SORTS, "createdAt", true, "id ASC");
        var where = spec.search().isEmpty() ? "" : " WHERE title ILIKE ? ESCAPE '\\'";
        var params = new ArrayList<Object>();
        if (!spec.search().isEmpty()) {
            params.add(ZelglihofAdminSupport.likePattern(spec.search()));
        }
        var total = jdbc.queryForObject(
                "SELECT count(*) FROM zelglihof.article" + where, Long.class, params.toArray());
        params.add(spec.size());
        params.add(spec.page() * spec.size());
        var items = jdbc.query(
                "SELECT " + COLUMNS + " FROM zelglihof.article" + where
                        + " ORDER BY " + spec.orderBy() + " LIMIT ? OFFSET ?",
                ArticleAdminService::map, params.toArray());
        return ZelglihofAdminSupport.paged(items, spec, total == null ? 0 : total);
    }

    @Transactional(readOnly = true)
    public ArticleResponse get(UUID id) {
        return find(id).orElseThrow(() -> ZelglihofAdminSupport.notFound("Article not found"));
    }

    @Transactional
    public ArticleResponse create(ArticleInput input) {
        var values = validated(input);
        var id = UUID.randomUUID();
        var now = ZelglihofAdminSupport.now();
        try {
            jdbc.update("""
                    INSERT INTO zelglihof.article (
                        id, slug, title, description, image_id, body, published, published_on,
                        created_at, updated_at
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    id, values.slug(), values.title(), values.description(), values.imageId(),
                    values.body(), values.published(), values.publishedOn(), now, now);
        } catch (DataIntegrityViolationException exception) {
            ZelglihofAdminSupport.translateIntegrity(exception);
        }
        return get(id);
    }

    @Transactional
    public ArticleResponse update(UUID id, ArticleInput input, String expectedUpdatedAt) {
        var values = validated(input);
        var expected = ZelglihofAdminSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        int updated;
        try {
            updated = jdbc.update("""
                    UPDATE zelglihof.article
                    SET slug = ?, title = ?, description = ?, image_id = ?, body = ?, published = ?,
                        published_on = ?,
                        updated_at = GREATEST(statement_timestamp(), updated_at + interval '1 microsecond')
                    WHERE id = ? AND updated_at = ?
                    """,
                    values.slug(), values.title(), values.description(), values.imageId(),
                    values.body(), values.published(), values.publishedOn(), id, expected);
        } catch (DataIntegrityViolationException exception) {
            ZelglihofAdminSupport.translateIntegrity(exception);
            return null;
        }
        if (updated == 0) {
            throw miss(id);
        }
        return get(id);
    }

    @Transactional
    public void delete(UUID id) {
        if (jdbc.update("DELETE FROM zelglihof.article WHERE id = ?", id) == 0) {
            throw ZelglihofAdminSupport.notFound("Article not found");
        }
    }

    private Validated validated(ArticleInput input) {
        var publishedOn = ZelglihofAdminSupport.parseOptionalDate(input.publishedOn(), "publishedOn");
        var published = Boolean.TRUE.equals(input.published());
        ZelglihofAdminSupport.requirePublication(published, publishedOn);
        var imageId = ZelglihofAdminSupport.parseOptionalUuid(input.imageId(), "imageId");
        if (imageId != null) {
            images.requireImage(imageId, SITE);
        }
        return new Validated(input.slug(), input.title(), input.description(), imageId,
                input.body(), published, publishedOn);
    }

    private RuntimeException miss(UUID id) {
        if (find(id).isEmpty()) {
            return ZelglihofAdminSupport.notFound("Article not found");
        }
        return ZelglihofAdminSupport.conflict();
    }

    private java.util.Optional<ArticleResponse> find(UUID id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM zelglihof.article WHERE id = ?",
                ArticleAdminService::map, id).stream().findFirst();
    }

    private static ArticleResponse map(ResultSet resultSet, int row) throws SQLException {
        var imageId = resultSet.getObject("image_id", UUID.class);
        var publishedOn = resultSet.getObject("published_on", LocalDate.class);
        return new ArticleResponse(
                resultSet.getObject("id", UUID.class).toString(),
                resultSet.getString("slug"),
                resultSet.getString("title"),
                resultSet.getString("description"),
                ZelglihofAdminSupport.uuid(imageId),
                resultSet.getString("body"),
                resultSet.getBoolean("published"),
                ZelglihofAdminSupport.date(publishedOn),
                ZelglihofAdminSupport.timestamp(resultSet.getObject("created_at", OffsetDateTime.class)),
                ZelglihofAdminSupport.timestamp(resultSet.getObject("updated_at", OffsetDateTime.class)));
    }

    private record Validated(
            String slug,
            String title,
            String description,
            UUID imageId,
            String body,
            boolean published,
            LocalDate publishedOn) {
    }
}
