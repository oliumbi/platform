package ch.oliumbi.platform.zelglihof.products;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.zelglihof.admin.ZelglihofAdminSupport;
import ch.oliumbi.platform.zelglihof.products.ProductAdminModels.ProductInput;
import ch.oliumbi.platform.zelglihof.products.ProductAdminModels.ProductResponse;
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
public class ProductAdminService {

    private static final String SITE = "zelglihof";
    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "created_at",
            "updatedAt", "updated_at",
            "name", "name",
            "visible", "visible",
            "reservable", "reservable",
            "startsAt", "starts_at",
            "endsAt", "ends_at",
            "archivedAt", "archived_at",
            "id", "id");
    private static final String COLUMNS = """
            id, name, description, body, image_id, visible, reservable, starts_at, ends_at,
            archived_at, archived_by, created_at, updated_at
            """;

    private final JdbcTemplate jdbc;
    private final AssetsService images;

    public ProductAdminService(JdbcTemplate jdbc, AssetsService images) {
        this.jdbc = jdbc;
        this.images = images;
    }

    @Transactional(readOnly = true)
    public PagedModel<ProductResponse> list(String page, String size, String search, String sort) {
        var spec = ZelglihofAdminSupport.page(page, size, search, sort, SORTS, "createdAt", true, "id ASC");
        var where = spec.search().isEmpty() ? "" : " WHERE name ILIKE ? ESCAPE '\\'";
        var params = new ArrayList<Object>();
        if (!spec.search().isEmpty()) {
            params.add(ZelglihofAdminSupport.likePattern(spec.search()));
        }
        var total = jdbc.queryForObject(
                "SELECT count(*) FROM zelglihof.product" + where, Long.class, params.toArray());
        params.add(spec.size());
        params.add(spec.page() * spec.size());
        var items = jdbc.query(
                "SELECT " + COLUMNS + " FROM zelglihof.product" + where
                        + " ORDER BY " + spec.orderBy() + " LIMIT ? OFFSET ?",
                ProductAdminService::map, params.toArray());
        return ZelglihofAdminSupport.paged(items, spec, total == null ? 0 : total);
    }

    @Transactional(readOnly = true)
    public ProductResponse get(UUID id) {
        return find(id).orElseThrow(() -> ZelglihofAdminSupport.notFound("Product not found"));
    }

    @Transactional
    public ProductResponse create(ProductInput input) {
        var values = validated(input);
        var id = UUID.randomUUID();
        var now = ZelglihofAdminSupport.now();
        try {
            jdbc.update("""
                    INSERT INTO zelglihof.product (
                        id, name, description, body, image_id, visible, reservable, starts_at, ends_at,
                        created_at, updated_at
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    id, values.name(), values.description(), values.body(), values.imageId(),
                    values.visible(), values.reservable(), values.startsAt(), values.endsAt(), now, now);
        } catch (DataIntegrityViolationException exception) {
            ZelglihofAdminSupport.translateIntegrity(exception);
        }
        return get(id);
    }

    @Transactional
    public ProductResponse update(UUID id, ProductInput input, String expectedUpdatedAt) {
        var values = validated(input);
        var expected = ZelglihofAdminSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        int updated;
        try {
            updated = jdbc.update("""
                    UPDATE zelglihof.product
                    SET name = ?, description = ?, body = ?, image_id = ?, visible = ?, reservable = ?,
                        starts_at = ?, ends_at = ?,
                        updated_at = GREATEST(statement_timestamp(), updated_at + interval '1 microsecond')
                    WHERE id = ? AND updated_at = ?
                    """,
                    values.name(), values.description(), values.body(), values.imageId(),
                    values.visible(), values.reservable(), values.startsAt(), values.endsAt(),
                    id, expected);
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
    public ProductResponse archive(UUID id, String expectedUpdatedAt, String actor) {
        var expected = ZelglihofAdminSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        int updated;
        try {
            updated = jdbc.update("""
                    UPDATE zelglihof.product
                    SET archived_at = GREATEST(statement_timestamp(), updated_at + interval '1 microsecond'),
                        archived_by = ?,
                        updated_at = GREATEST(statement_timestamp(), updated_at + interval '1 microsecond')
                    WHERE id = ? AND archived_at IS NULL AND updated_at = ?
                    """, actor, id, expected);
        } catch (DataIntegrityViolationException exception) {
            ZelglihofAdminSupport.translateIntegrity(exception);
            return null;
        }
        if (updated == 0) {
            var current = find(id).orElseThrow(() -> ZelglihofAdminSupport.notFound("Product not found"));
            var currentUpdatedAt = ZelglihofAdminSupport.parseTimestamp(current.updatedAt(), "updatedAt");
            if (!ZelglihofAdminSupport.sameInstant(currentUpdatedAt, expected)) {
                throw ZelglihofAdminSupport.conflict();
            }
            throw ZelglihofAdminSupport.forbidden("Record not found or no longer editable");
        }
        return get(id);
    }

    @Transactional
    public void delete(UUID id) {
        // Product deletion would cascade through variants and orphan reservation
        // history; the Studio retires products by archiving them instead.
        throw ZelglihofAdminSupport.forbidden(
                "Products cannot be deleted while reservation lifecycle is unresolved; make the product unavailable instead");
    }

    private Validated validated(ProductInput input) {
        var startsAt = ZelglihofAdminSupport.parseOptionalTimestamp(input.startsAt(), "startsAt");
        var endsAt = ZelglihofAdminSupport.parseOptionalTimestamp(input.endsAt(), "endsAt");
        ZelglihofAdminSupport.requireOptionalTimestampRange(startsAt, endsAt);
        var imageId = ZelglihofAdminSupport.parseOptionalUuid(input.imageId(), "imageId");
        if (imageId != null) {
            images.requireImage(imageId, SITE);
        }
        return new Validated(input.name(), input.description(), input.body(), imageId,
                Boolean.TRUE.equals(input.visible()), Boolean.TRUE.equals(input.reservable()),
                startsAt, endsAt);
    }

    private RuntimeException miss(UUID id) {
        if (find(id).isEmpty()) {
            return ZelglihofAdminSupport.notFound("Product not found");
        }
        return ZelglihofAdminSupport.conflict();
    }

    private java.util.Optional<ProductResponse> find(UUID id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM zelglihof.product WHERE id = ?",
                ProductAdminService::map, id).stream().findFirst();
    }

    private static ProductResponse map(ResultSet resultSet, int row) throws SQLException {
        var imageId = resultSet.getObject("image_id", UUID.class);
        return new ProductResponse(
                resultSet.getObject("id", UUID.class).toString(),
                resultSet.getString("name"),
                resultSet.getString("description"),
                resultSet.getString("body"),
                ZelglihofAdminSupport.uuid(imageId),
                resultSet.getBoolean("visible"),
                resultSet.getBoolean("reservable"),
                ZelglihofAdminSupport.timestamp(resultSet.getObject("starts_at", OffsetDateTime.class)),
                ZelglihofAdminSupport.timestamp(resultSet.getObject("ends_at", OffsetDateTime.class)),
                ZelglihofAdminSupport.timestamp(resultSet.getObject("archived_at", OffsetDateTime.class)),
                resultSet.getString("archived_by"),
                ZelglihofAdminSupport.timestamp(resultSet.getObject("created_at", OffsetDateTime.class)),
                ZelglihofAdminSupport.timestamp(resultSet.getObject("updated_at", OffsetDateTime.class)));
    }

    private record Validated(
            String name,
            String description,
            String body,
            UUID imageId,
            boolean visible,
            boolean reservable,
            OffsetDateTime startsAt,
            OffsetDateTime endsAt) {
    }
}
