package ch.oliumbi.platform.zelglihof.promotions;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.zelglihof.admin.ZelglihofAdminSupport;
import ch.oliumbi.platform.zelglihof.promotions.PromotionAdminModels.PromotionInput;
import ch.oliumbi.platform.zelglihof.promotions.PromotionAdminModels.PromotionResponse;
import java.sql.ResultSet;
import java.sql.SQLException;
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
public class ZelglihofPromotionAdminService {

    private static final String SITE = "zelglihof";
    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "created_at",
            "updatedAt", "updated_at",
            "title", "title",
            "startsAt", "starts_at",
            "endsAt", "ends_at",
            "id", "id");
    private static final String COLUMNS = """
            id, title, description, link, image_id, starts_at, ends_at, created_at, updated_at
            """;

    private final JdbcTemplate jdbc;
    private final AssetsService images;

    public ZelglihofPromotionAdminService(JdbcTemplate jdbc, AssetsService images) {
        this.jdbc = jdbc;
        this.images = images;
    }

    @Transactional(readOnly = true)
    public PagedModel<PromotionResponse> list(String page, String size, String search, String sort) {
        var spec = ZelglihofAdminSupport.page(page, size, search, sort, SORTS, "createdAt", true, "id ASC");
        var where = spec.search().isEmpty() ? "" : " WHERE title ILIKE ? ESCAPE '\\'";
        var params = new ArrayList<Object>();
        if (!spec.search().isEmpty()) {
            params.add(ZelglihofAdminSupport.likePattern(spec.search()));
        }
        var total = jdbc.queryForObject(
                "SELECT count(*) FROM zelglihof.promotion" + where, Long.class, params.toArray());
        params.add(spec.size());
        params.add(spec.page() * spec.size());
        var items = jdbc.query(
                "SELECT " + COLUMNS + " FROM zelglihof.promotion" + where
                        + " ORDER BY " + spec.orderBy() + " LIMIT ? OFFSET ?",
                ZelglihofPromotionAdminService::map, params.toArray());
        return ZelglihofAdminSupport.paged(items, spec, total == null ? 0 : total);
    }

    @Transactional(readOnly = true)
    public PromotionResponse get(UUID id) {
        return find(id).orElseThrow(() -> ZelglihofAdminSupport.notFound("Promotion not found"));
    }

    @Transactional
    public PromotionResponse create(PromotionInput input) {
        var values = validated(input);
        var id = UUID.randomUUID();
        var now = ZelglihofAdminSupport.now();
        try {
            jdbc.update("""
                    INSERT INTO zelglihof.promotion (
                        id, title, description, link, image_id, starts_at, ends_at, created_at, updated_at
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    id, values.title(), values.description(), values.link(), values.imageId(),
                    values.startsAt(), values.endsAt(), now, now);
        } catch (DataIntegrityViolationException exception) {
            ZelglihofAdminSupport.translateIntegrity(exception);
        }
        return get(id);
    }

    @Transactional
    public PromotionResponse update(UUID id, PromotionInput input, String expectedUpdatedAt) {
        var values = validated(input);
        var expected = ZelglihofAdminSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        int updated;
        try {
            updated = jdbc.update("""
                    UPDATE zelglihof.promotion
                    SET title = ?, description = ?, link = ?, image_id = ?, starts_at = ?, ends_at = ?,
                        updated_at = GREATEST(statement_timestamp(), updated_at + interval '1 microsecond')
                    WHERE id = ? AND updated_at = ?
                    """,
                    values.title(), values.description(), values.link(), values.imageId(),
                    values.startsAt(), values.endsAt(), id, expected);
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
        if (jdbc.update("DELETE FROM zelglihof.promotion WHERE id = ?", id) == 0) {
            throw ZelglihofAdminSupport.notFound("Promotion not found");
        }
    }

    private Validated validated(PromotionInput input) {
        ZelglihofAdminSupport.requireValidLink(input.link());
        var startsAt = ZelglihofAdminSupport.parseTimestamp(input.startsAt(), "startsAt");
        var endsAt = ZelglihofAdminSupport.parseTimestamp(input.endsAt(), "endsAt");
        ZelglihofAdminSupport.requireTimestampRange(startsAt, endsAt);
        var imageId = ZelglihofAdminSupport.parseOptionalUuid(input.imageId(), "imageId");
        if (imageId != null) {
            images.requireImage(imageId, SITE);
        }
        return new Validated(input.title(), input.description(), input.link(), imageId, startsAt, endsAt);
    }

    private RuntimeException miss(UUID id) {
        if (find(id).isEmpty()) {
            return ZelglihofAdminSupport.notFound("Promotion not found");
        }
        return ZelglihofAdminSupport.conflict();
    }

    private java.util.Optional<PromotionResponse> find(UUID id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM zelglihof.promotion WHERE id = ?",
                ZelglihofPromotionAdminService::map, id).stream().findFirst();
    }

    private static PromotionResponse map(ResultSet resultSet, int row) throws SQLException {
        var imageId = resultSet.getObject("image_id", UUID.class);
        return new PromotionResponse(
                resultSet.getObject("id", UUID.class).toString(),
                resultSet.getString("title"),
                resultSet.getString("description"),
                resultSet.getString("link"),
                ZelglihofAdminSupport.uuid(imageId),
                ZelglihofAdminSupport.timestamp(resultSet.getObject("starts_at", OffsetDateTime.class)),
                ZelglihofAdminSupport.timestamp(resultSet.getObject("ends_at", OffsetDateTime.class)),
                ZelglihofAdminSupport.timestamp(resultSet.getObject("created_at", OffsetDateTime.class)),
                ZelglihofAdminSupport.timestamp(resultSet.getObject("updated_at", OffsetDateTime.class)));
    }

    private record Validated(
            String title,
            String description,
            String link,
            UUID imageId,
            OffsetDateTime startsAt,
            OffsetDateTime endsAt) {
    }
}
