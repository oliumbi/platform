package ch.oliumbi.platform.zelglihof.reservations;

import ch.oliumbi.platform.zelglihof.admin.ZelglihofAdminSupport;
import ch.oliumbi.platform.zelglihof.reservations.ProductReservationAdminModels.ProductReservationResponse;
import ch.oliumbi.platform.zelglihof.reservations.ProductReservationAdminModels.ReservationCancelRequest;
import ch.oliumbi.platform.zelglihof.reservations.ProductReservationAdminModels.ReservationStatusInput;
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
public class ProductReservationAdminService {

    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "created_at",
            "updatedAt", "updated_at",
            "name", "name",
            "status", "status",
            "productId", "product_id",
            "productName", "product_name",
            "variantName", "variant_name",
            "id", "id");
    private static final String COLUMNS = """
            id, product_id, product_variant_id, product_name, variant_name, variant_description,
            variant_quantity, variant_price, name, phone, email, quantity, note, status,
            cancelled_at, cancelled_by, cancellation_reason, stock_restored, submission_id,
            created_at, updated_at
            """;

    private final JdbcTemplate jdbc;

    public ProductReservationAdminService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public PagedModel<ProductReservationResponse> list(String productId,
                                                       String page,
                                                       String size,
                                                       String search,
                                                       String sort) {
        var spec = ZelglihofAdminSupport.page(page, size, search, sort, SORTS, "createdAt", true, "id ASC");
        var parent = ZelglihofAdminSupport.parseOptionalUuid(productId, "productId");
        var where = new StringBuilder(" WHERE 1=1");
        var params = new ArrayList<Object>();
        if (parent != null) {
            where.append(" AND product_id = ?");
            params.add(parent);
        }
        if (!spec.search().isEmpty()) {
            where.append(" AND name ILIKE ? ESCAPE '\\'");
            params.add(ZelglihofAdminSupport.likePattern(spec.search()));
        }
        var total = jdbc.queryForObject(
                "SELECT count(*) FROM zelglihof.product_reservation" + where, Long.class, params.toArray());
        params.add(spec.size());
        params.add(spec.page() * spec.size());
        var items = jdbc.query(
                "SELECT " + COLUMNS + " FROM zelglihof.product_reservation" + where
                        + " ORDER BY " + spec.orderBy() + " LIMIT ? OFFSET ?",
                ProductReservationAdminService::map, params.toArray());
        return ZelglihofAdminSupport.paged(items, spec, total == null ? 0 : total);
    }

    @Transactional(readOnly = true)
    public ProductReservationResponse get(UUID id) {
        return find(id)
                .map(ProductReservationAdminService::response)
                .orElseThrow(() -> ZelglihofAdminSupport.notFound("Reservation not found"));
    }

    @Transactional
    public ProductReservationResponse updateStatus(UUID id,
                                                   ReservationStatusInput input,
                                                   String expectedUpdatedAt) {
        if ("cancelled".equals(input.status())) {
            throw ZelglihofAdminSupport.forbidden(
                    "Reservations are cancelled through the dedicated cancellation action");
        }
        var current = find(id).orElseThrow(() -> ZelglihofAdminSupport.notFound("Reservation not found"));
        if ("cancelled".equals(current.status())) {
            throw ZelglihofAdminSupport.forbidden("Cancelled reservations cannot change status");
        }
        var expected = ZelglihofAdminSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        int updated;
        try {
            updated = jdbc.update("""
                    UPDATE zelglihof.product_reservation
                    SET status = ?,
                        updated_at = GREATEST(statement_timestamp(), updated_at + interval '1 microsecond')
                    WHERE id = ? AND status <> 'cancelled' AND updated_at = ?
                    """, input.status(), id, expected);
        } catch (DataIntegrityViolationException exception) {
            ZelglihofAdminSupport.translateIntegrity(exception);
            return null;
        }
        if (updated == 0) {
            var latest = find(id).orElseThrow(() -> ZelglihofAdminSupport.notFound("Reservation not found"));
            var latestUpdatedAt = latest.updatedAt();
            if (!ZelglihofAdminSupport.sameInstant(latestUpdatedAt, expected)) {
                throw ZelglihofAdminSupport.conflict();
            }
            if ("cancelled".equals(latest.status())) {
                throw ZelglihofAdminSupport.forbidden("Cancelled reservations cannot change status");
            }
            throw ZelglihofAdminSupport.conflict();
        }
        return get(id);
    }

    @Transactional
    public ProductReservationResponse cancel(UUID id, ReservationCancelRequest request, String actor) {
        var expected = ZelglihofAdminSupport.parseTimestamp(request.updatedAt(), "updatedAt");
        var locked = jdbc.query("""
                SELECT %s FROM zelglihof.product_reservation WHERE id = ? FOR UPDATE
                """.formatted(COLUMNS), ProductReservationAdminService::row, id);
        if (locked.isEmpty()) {
            throw ZelglihofAdminSupport.notFound("Reservation not found");
        }
        var current = locked.getFirst();
        if (!ZelglihofAdminSupport.sameInstant(current.updatedAt(), expected)) {
            throw ZelglihofAdminSupport.conflict();
        }

        // The variant row lock serializes stock restoration with concurrent
        // reservations and cancellations before deciding whether to restore.
        var variantExists = false;
        Integer variantCurrentQuantity = null;
        if (current.variantQuantity() != null && current.productVariantId() != null) {
            var lockedVariant = jdbc.query(
                    "SELECT quantity FROM zelglihof.product_variant WHERE id = ? FOR UPDATE",
                    (resultSet, row) -> resultSet.getObject("quantity", Integer.class),
                    current.productVariantId());
            variantExists = !lockedVariant.isEmpty();
            variantCurrentQuantity = variantExists ? lockedVariant.getFirst() : null;
        }

        if (!"new".equals(current.status()) && !"in-progress".equals(current.status())) {
            throw ZelglihofAdminSupport.forbidden("cancelled".equals(current.status())
                    ? "Reservation is already cancelled"
                    : "Only new or in-progress reservations can be cancelled");
        }
        var restoreStock = current.variantQuantity() != null
                && variantExists
                && variantCurrentQuantity != null;
        var now = ZelglihofAdminSupport.nextTimestamp(current.updatedAt());

        if (restoreStock && current.productVariantId() != null) {
            jdbc.update("""
                    UPDATE zelglihof.product_variant
                    SET quantity = quantity + ?, updated_at = ?
                    WHERE id = ? AND quantity IS NOT NULL
                    """, current.quantity(), now, current.productVariantId());
        }

        var updated = jdbc.query("""
                UPDATE zelglihof.product_reservation
                SET status = 'cancelled',
                    cancelled_at = ?,
                    cancelled_by = ?,
                    cancellation_reason = ?,
                    stock_restored = ?,
                    updated_at = ?
                WHERE id = ? AND updated_at = ? AND status IN ('new', 'in-progress')
                  AND cancelled_at IS NULL
                RETURNING %s
                """.formatted(COLUMNS),
                ProductReservationAdminService::row,
                now, actor, request.reason(), restoreStock, now, id, expected);
        if (updated.isEmpty()) {
            throw ZelglihofAdminSupport.conflict();
        }
        return response(updated.getFirst());
    }

    @Transactional
    public void delete(UUID id) {
        throw ZelglihofAdminSupport.forbidden("Reservation history cannot be deleted");
    }

    private java.util.Optional<ReservationRow> find(UUID id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM zelglihof.product_reservation WHERE id = ?",
                ProductReservationAdminService::row, id).stream().findFirst();
    }

    private static ReservationRow row(ResultSet resultSet, int row) throws SQLException {
        return new ReservationRow(
                resultSet.getObject("id", UUID.class),
                resultSet.getObject("product_id", UUID.class),
                resultSet.getObject("product_variant_id", UUID.class),
                resultSet.getString("product_name"),
                resultSet.getString("variant_name"),
                resultSet.getString("variant_description"),
                resultSet.getObject("variant_quantity", Integer.class),
                resultSet.getString("variant_price"),
                resultSet.getString("name"),
                resultSet.getString("phone"),
                resultSet.getString("email"),
                resultSet.getObject("quantity", Integer.class),
                resultSet.getString("note"),
                resultSet.getString("status"),
                resultSet.getObject("cancelled_at", OffsetDateTime.class),
                resultSet.getString("cancelled_by"),
                resultSet.getString("cancellation_reason"),
                resultSet.getBoolean("stock_restored"),
                resultSet.getObject("submission_id", UUID.class),
                resultSet.getObject("created_at", OffsetDateTime.class),
                resultSet.getObject("updated_at", OffsetDateTime.class));
    }

    private static ProductReservationResponse map(ResultSet resultSet, int row) throws SQLException {
        return response(row(resultSet, row));
    }

    private static ProductReservationResponse response(ReservationRow row) {
        return new ProductReservationResponse(
                row.id().toString(),
                ZelglihofAdminSupport.uuid(row.productId()),
                ZelglihofAdminSupport.uuid(row.productVariantId()),
                row.productName(),
                row.variantName(),
                row.variantDescription(),
                row.variantQuantity(),
                row.variantPrice(),
                row.name(),
                row.phone(),
                row.email(),
                row.quantity(),
                row.note(),
                row.status(),
                ZelglihofAdminSupport.timestamp(row.cancelledAt()),
                row.cancelledBy(),
                row.cancellationReason(),
                row.stockRestored(),
                ZelglihofAdminSupport.uuid(row.submissionId()),
                ZelglihofAdminSupport.timestamp(row.createdAt()),
                ZelglihofAdminSupport.timestamp(row.updatedAt()));
    }

    private record ReservationRow(
            UUID id,
            UUID productId,
            UUID productVariantId,
            String productName,
            String variantName,
            String variantDescription,
            Integer variantQuantity,
            String variantPrice,
            String name,
            String phone,
            String email,
            Integer quantity,
            String note,
            String status,
            OffsetDateTime cancelledAt,
            String cancelledBy,
            String cancellationReason,
            boolean stockRestored,
            UUID submissionId,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {
    }
}
