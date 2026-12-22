package ch.oliumbi.platform.jublawoma.donations;

import ch.oliumbi.platform.jublawoma.admin.JublawomaAdminSupport;
import ch.oliumbi.platform.jublawoma.donations.DonationCommitmentModels.DonationCommitmentResponse;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.web.PagedModel;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DonationCommitmentAdminService {

    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "created_at",
            "updatedAt", "updated_at",
            "name", "name",
            "donationTitle", "donation_title",
            "itemName", "item_name",
            "id", "id");
    private static final String COLUMNS = """
            id, donation_id, donation_item_id, donation_title, item_name, item_detail,
            item_quantity::text AS item_quantity, step::text AS step, unit, name, phone,
            quantity::text AS quantity, note, submission_id, created_at, updated_at
            """;

    private final JdbcTemplate jdbc;

    public DonationCommitmentAdminService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public PagedModel<DonationCommitmentResponse> list(String donationId,
                                                       String page,
                                                       String size,
                                                       String search,
                                                       String sort) {
        var spec = JublawomaAdminSupport.page(page, size, search, sort, SORTS, "createdAt", true, "id ASC");
        var where = new StringBuilder(" WHERE 1 = 1");
        var params = new ArrayList<Object>();
        if (donationId != null && !donationId.isBlank()) {
            where.append(" AND donation_id = ?");
            params.add(JublawomaAdminSupport.parseUuid(donationId, "donationId"));
        }
        if (!spec.search().isEmpty()) {
            where.append(" AND name ILIKE ? ESCAPE '\\'");
            params.add(JublawomaAdminSupport.likePattern(spec.search()));
        }
        var total = jdbc.queryForObject(
                "SELECT count(*) FROM jublawoma.donation_commitment" + where, Long.class, params.toArray());
        params.add(spec.size());
        params.add(spec.page() * spec.size());
        var items = jdbc.query(
                "SELECT " + COLUMNS + " FROM jublawoma.donation_commitment" + where
                        + " ORDER BY " + spec.orderBy() + " LIMIT ? OFFSET ?",
                DonationCommitmentAdminService::map, params.toArray());
        return JublawomaAdminSupport.paged(items, spec, total == null ? 0 : total);
    }

    @Transactional(readOnly = true)
    public DonationCommitmentResponse get(UUID id) {
        return find(id).orElseThrow(() -> JublawomaAdminSupport.notFound("Donation commitment not found"));
    }

    @Transactional
    public void delete(UUID id) {
        if (jdbc.update("DELETE FROM jublawoma.donation_commitment WHERE id = ?", id) == 0) {
            throw JublawomaAdminSupport.notFound("Donation commitment not found");
        }
    }

    private java.util.Optional<DonationCommitmentResponse> find(UUID id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM jublawoma.donation_commitment WHERE id = ?",
                DonationCommitmentAdminService::map, id).stream().findFirst();
    }

    private static DonationCommitmentResponse map(ResultSet resultSet, int row) throws SQLException {
        var donationId = resultSet.getObject("donation_id", UUID.class);
        var donationItemId = resultSet.getObject("donation_item_id", UUID.class);
        var submissionId = resultSet.getObject("submission_id", UUID.class);
        return new DonationCommitmentResponse(
                resultSet.getObject("id", UUID.class).toString(),
                donationId == null ? null : donationId.toString(),
                donationItemId == null ? null : donationItemId.toString(),
                resultSet.getString("donation_title"),
                resultSet.getString("item_name"),
                resultSet.getString("item_detail"),
                resultSet.getString("item_quantity"),
                resultSet.getString("step"),
                resultSet.getString("unit"),
                resultSet.getString("name"),
                resultSet.getString("phone"),
                resultSet.getString("quantity"),
                resultSet.getString("note"),
                submissionId == null ? null : submissionId.toString(),
                JublawomaAdminSupport.timestamp(resultSet.getObject("created_at", OffsetDateTime.class)),
                JublawomaAdminSupport.timestamp(resultSet.getObject("updated_at", OffsetDateTime.class)));
    }
}
