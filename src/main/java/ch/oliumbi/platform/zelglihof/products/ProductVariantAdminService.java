package ch.oliumbi.platform.zelglihof.products;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.zelglihof.admin.ZelglihofAdminSupport;
import ch.oliumbi.platform.zelglihof.products.ProductVariantAdminModels.ProductVariantInput;
import ch.oliumbi.platform.zelglihof.products.ProductVariantAdminModels.ProductVariantResponse;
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
public class ProductVariantAdminService {

    private static final String SITE = "zelglihof";
    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "created_at",
            "updatedAt", "updated_at",
            "name", "name",
            "productId", "product_id",
            "price", "price",
            "quantity", "quantity",
            "archivedAt", "archived_at",
            "id", "id");
    private static final String COLUMNS = """
            id, product_id, name, description, image_id, price, quantity, archived_at, archived_by,
            created_at, updated_at
            """;

    private final JdbcTemplate jdbc;
    private final AssetsService images;

    public ProductVariantAdminService(JdbcTemplate jdbc, AssetsService images) {
        this.jdbc = jdbc;
        this.images = images;
    }

    @Transactional(readOnly = true)
    public PagedModel<ProductVariantResponse> list(String productId,
                                                   String page,
                                                   String size,
                                                   String search,
                                                   String sort) {
        var parent = ZelglihofAdminSupport.parseUuid(productId, "productId");
        var spec = ZelglihofAdminSupport.page(page, size, search, sort, SORTS, "createdAt", true, "id ASC");
        var where = new StringBuilder(" WHERE product_id = ?");
        var params = new ArrayList<Object>();
        params.add(parent);
        if (!spec.search().isEmpty()) {
            where.append(" AND name ILIKE ? ESCAPE '\\'");
            params.add(ZelglihofAdminSupport.likePattern(spec.search()));
        }
        var total = jdbc.queryForObject(
                "SELECT count(*) FROM zelglihof.product_variant" + where, Long.class, params.toArray());
        params.add(spec.size());
        params.add(spec.page() * spec.size());
        var items = jdbc.query(
                "SELECT " + COLUMNS + " FROM zelglihof.product_variant" + where
                        + " ORDER BY " + spec.orderBy() + " LIMIT ? OFFSET ?",
                ProductVariantAdminService::map, params.toArray());
        return ZelglihofAdminSupport.paged(items, spec, total == null ? 0 : total);
    }

    @Transactional(readOnly = true)
    public ProductVariantResponse get(UUID id) {
        return find(id).orElseThrow(() -> ZelglihofAdminSupport.notFound("Product variant not found"));
    }

    @Transactional
    public ProductVariantResponse create(ProductVariantInput input) {
        var values = validated(input);
        requireProduct(values.productId());
        var id = UUID.randomUUID();
        var now = ZelglihofAdminSupport.now();
        try {
            jdbc.update("""
                    INSERT INTO zelglihof.product_variant (
                        id, product_id, name, description, image_id, price, quantity, created_at, updated_at
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    id, values.productId(), values.name(), values.description(), values.imageId(),
                    values.price(), values.quantity(), now, now);
        } catch (DataIntegrityViolationException exception) {
            ZelglihofAdminSupport.translateIntegrity(exception);
        }
        return get(id);
    }

    @Transactional
    public ProductVariantResponse update(UUID id, ProductVariantInput input, String expectedUpdatedAt) {
        var values = validated(input);
        var current = find(id).orElseThrow(() -> ZelglihofAdminSupport.notFound("Product variant not found"));
        if (!current.productId().equals(values.productId().toString())) {
            throw ZelglihofAdminSupport.validation(
                    "Key does not match the identity columns of zelglihof.product_variant");
        }
        var expected = ZelglihofAdminSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        int updated;
        try {
            updated = jdbc.update("""
                    UPDATE zelglihof.product_variant
                    SET name = ?, description = ?, image_id = ?, price = ?, quantity = ?,
                        updated_at = GREATEST(statement_timestamp(), updated_at + interval '1 microsecond')
                    WHERE id = ? AND product_id = ? AND updated_at = ?
                    """,
                    values.name(), values.description(), values.imageId(), values.price(),
                    values.quantity(), id, values.productId(), expected);
        } catch (DataIntegrityViolationException exception) {
            ZelglihofAdminSupport.translateIntegrity(exception);
            return null;
        }
        if (updated == 0) {
            if (find(id).isEmpty()) {
                throw ZelglihofAdminSupport.notFound("Product variant not found");
            }
            throw ZelglihofAdminSupport.conflict();
        }
        return get(id);
    }

    @Transactional
    public ProductVariantResponse archive(UUID id, String expectedUpdatedAt, String actor) {
        var expected = ZelglihofAdminSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        int updated;
        try {
            updated = jdbc.update("""
                    UPDATE zelglihof.product_variant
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
            var current = find(id).orElseThrow(() -> ZelglihofAdminSupport.notFound("Product variant not found"));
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
        // Reservations keep snapshots, but deleting a variant also destroys the
        // stock row a future cancellation policy needs to restore.
        throw ZelglihofAdminSupport.forbidden(
                "Product variants cannot be deleted while reservation history depends on them");
    }

    private Validated validated(ProductVariantInput input) {
        var productId = ZelglihofAdminSupport.parseUuid(input.productId(), "productId");
        var imageId = ZelglihofAdminSupport.parseOptionalUuid(input.imageId(), "imageId");
        if (imageId != null) {
            images.requireImage(imageId, SITE);
        }
        if (input.quantity() != null && input.quantity() < 0) {
            throw ZelglihofAdminSupport.validation("quantity must not be negative");
        }
        return new Validated(productId, input.name(), input.description(), imageId,
                input.price(), input.quantity());
    }

    private void requireProduct(UUID productId) {
        var found = jdbc.query("SELECT 1 FROM zelglihof.product WHERE id = ?",
                (resultSet, row) -> 1, productId);
        if (found.isEmpty()) {
            throw ZelglihofAdminSupport.notFound("Product not found");
        }
    }

    private java.util.Optional<ProductVariantResponse> find(UUID id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM zelglihof.product_variant WHERE id = ?",
                ProductVariantAdminService::map, id).stream().findFirst();
    }

    private static ProductVariantResponse map(ResultSet resultSet, int row) throws SQLException {
        var imageId = resultSet.getObject("image_id", UUID.class);
        return new ProductVariantResponse(
                resultSet.getObject("id", UUID.class).toString(),
                resultSet.getObject("product_id", UUID.class).toString(),
                resultSet.getString("name"),
                resultSet.getString("description"),
                ZelglihofAdminSupport.uuid(imageId),
                resultSet.getString("price"),
                resultSet.getObject("quantity", Integer.class),
                ZelglihofAdminSupport.timestamp(resultSet.getObject("archived_at", OffsetDateTime.class)),
                resultSet.getString("archived_by"),
                ZelglihofAdminSupport.timestamp(resultSet.getObject("created_at", OffsetDateTime.class)),
                ZelglihofAdminSupport.timestamp(resultSet.getObject("updated_at", OffsetDateTime.class)));
    }

    private record Validated(
            UUID productId,
            String name,
            String description,
            UUID imageId,
            String price,
            Integer quantity) {
    }
}
