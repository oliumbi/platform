package ch.oliumbi.platform.jublawoma.donations;

import ch.oliumbi.platform.jublawoma.admin.JublawomaAdminSupport;
import ch.oliumbi.platform.jublawoma.donations.DonationItemModels.DonationItemInput;
import ch.oliumbi.platform.jublawoma.donations.DonationItemModels.DonationItemResponse;
import java.math.BigDecimal;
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
public class DonationItemAdminService {

    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "created_at",
            "updatedAt", "updated_at",
            "name", "name",
            "unit", "unit",
            "id", "id");
    private static final String COLUMNS = """
            id, donation_id, name, detail, quantity::text AS quantity, step::text AS step, unit, created_at, updated_at
            """;

    private final JdbcTemplate jdbc;

    public DonationItemAdminService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public PagedModel<DonationItemResponse> list(String donationId,
                                                 String page,
                                                 String size,
                                                 String search,
                                                 String sort) {
        var parent = JublawomaAdminSupport.parseUuid(donationId, "donationId");
        var spec = JublawomaAdminSupport.page(page, size, search, sort, SORTS, "createdAt", true, "id ASC");
        var where = new StringBuilder(" WHERE donation_id = ?");
        var params = new ArrayList<Object>();
        params.add(parent);
        if (!spec.search().isEmpty()) {
            where.append(" AND name ILIKE ? ESCAPE '\\'");
            params.add(JublawomaAdminSupport.likePattern(spec.search()));
        }
        var total = jdbc.queryForObject(
                "SELECT count(*) FROM jublawoma.donation_item" + where, Long.class, params.toArray());
        params.add(spec.size());
        params.add(spec.page() * spec.size());
        var items = jdbc.query(
                "SELECT " + COLUMNS + " FROM jublawoma.donation_item" + where
                        + " ORDER BY " + spec.orderBy() + " LIMIT ? OFFSET ?",
                DonationItemAdminService::map, params.toArray());
        return JublawomaAdminSupport.paged(items, spec, total == null ? 0 : total);
    }

    @Transactional(readOnly = true)
    public DonationItemResponse get(UUID id) {
        return find(id).orElseThrow(() -> JublawomaAdminSupport.notFound("Donation item not found"));
    }

    @Transactional
    public DonationItemResponse create(DonationItemInput input) {
        var values = validated(input);
        requireDonation(values.donationId());
        var id = UUID.randomUUID();
        var now = JublawomaAdminSupport.now();
        try {
            jdbc.update("""
                    INSERT INTO jublawoma.donation_item (
                        id, donation_id, name, detail, quantity, step, unit, created_at, updated_at
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    id, values.donationId(), values.name(), values.detail(),
                    values.quantity(), values.step(), values.unit(), now, now);
        } catch (DataIntegrityViolationException exception) {
            JublawomaAdminSupport.translateIntegrity(exception);
        }
        return get(id);
    }

    @Transactional
    public DonationItemResponse update(UUID id, DonationItemInput input, String expectedUpdatedAt) {
        var values = validated(input);
        var current = currentParent(id);
        if (current == null) {
            throw JublawomaAdminSupport.notFound("Donation item not found");
        }
        if (!current.equals(values.donationId())) {
            throw JublawomaAdminSupport.validation(
                    "Key does not match the identity columns of jublawoma.donation_item");
        }
        var expected = JublawomaAdminSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        int updated;
        try {
            updated = jdbc.update("""
                    UPDATE jublawoma.donation_item
                    SET name = ?, detail = ?, quantity = ?, step = ?, unit = ?, updated_at = ?
                    WHERE id = ? AND donation_id = ? AND updated_at = ?
                    """,
                    values.name(), values.detail(), values.quantity(), values.step(), values.unit(),
                    JublawomaAdminSupport.now(), id, values.donationId(), expected);
        } catch (DataIntegrityViolationException exception) {
            JublawomaAdminSupport.translateIntegrity(exception);
            return null;
        }
        if (updated == 0) {
            if (find(id).isEmpty()) {
                throw JublawomaAdminSupport.notFound("Donation item not found");
            }
            throw JublawomaAdminSupport.conflict();
        }
        return get(id);
    }

    @Transactional
    public void delete(UUID id) {
        if (jdbc.update("DELETE FROM jublawoma.donation_item WHERE id = ?", id) == 0) {
            throw JublawomaAdminSupport.notFound("Donation item not found");
        }
    }

    private Validated validated(DonationItemInput input) {
        var donationId = JublawomaAdminSupport.parseUuid(input.donationId(), "donationId");
        var quantity = JublawomaAdminSupport.parseDecimal(input.quantity(), "quantity");
        var step = JublawomaAdminSupport.parseDecimal(input.step(), "step");
        if (quantity.signum() <= 0) {
            throw JublawomaAdminSupport.validation("quantity must be positive");
        }
        if (step.signum() <= 0) {
            throw JublawomaAdminSupport.validation("step must be positive");
        }
        return new Validated(donationId, input.name(), input.detail(), quantity, step, input.unit());
    }

    private void requireDonation(UUID donationId) {
        var found = jdbc.query("SELECT 1 FROM jublawoma.donation WHERE id = ?",
                (resultSet, row) -> 1, donationId);
        if (found.isEmpty()) {
            throw JublawomaAdminSupport.notFound("Donation not found");
        }
    }

    private UUID currentParent(UUID id) {
        return jdbc.query("SELECT donation_id FROM jublawoma.donation_item WHERE id = ?",
                (resultSet, row) -> resultSet.getObject("donation_id", UUID.class), id)
                .stream().findFirst().orElse(null);
    }

    private java.util.Optional<DonationItemResponse> find(UUID id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM jublawoma.donation_item WHERE id = ?",
                DonationItemAdminService::map, id).stream().findFirst();
    }

    private static DonationItemResponse map(ResultSet resultSet, int row) throws SQLException {
        return new DonationItemResponse(
                resultSet.getObject("id", UUID.class).toString(),
                resultSet.getObject("donation_id", UUID.class).toString(),
                resultSet.getString("name"),
                resultSet.getString("detail"),
                resultSet.getString("quantity"),
                resultSet.getString("step"),
                resultSet.getString("unit"),
                JublawomaAdminSupport.timestamp(resultSet.getObject("created_at", OffsetDateTime.class)),
                JublawomaAdminSupport.timestamp(resultSet.getObject("updated_at", OffsetDateTime.class)));
    }

    private record Validated(
            UUID donationId,
            String name,
            String detail,
            BigDecimal quantity,
            BigDecimal step,
            String unit) {
    }
}
