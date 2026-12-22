package ch.oliumbi.platform.jublawoma.donations;

import ch.oliumbi.platform.jublawoma.admin.JublawomaAdminSupport;
import ch.oliumbi.platform.jublawoma.donations.DonationModels.DonationInput;
import ch.oliumbi.platform.jublawoma.donations.DonationModels.DonationResponse;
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
public class DonationAdminService {

    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "created_at",
            "updatedAt", "updated_at",
            "title", "title",
            "startsAt", "starts_at",
            "endsAt", "ends_at",
            "id", "id");
    private static final String COLUMNS = "id, title, description, contact, starts_at, ends_at, created_at, updated_at";

    private final JdbcTemplate jdbc;

    public DonationAdminService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public PagedModel<DonationResponse> list(String page, String size, String search, String sort) {
        var spec = JublawomaAdminSupport.page(page, size, search, sort, SORTS, "createdAt", true, "id ASC");
        var where = spec.search().isEmpty() ? "" : " WHERE title ILIKE ? ESCAPE '\\'";
        var params = new ArrayList<Object>();
        if (!spec.search().isEmpty()) {
            params.add(JublawomaAdminSupport.likePattern(spec.search()));
        }
        var total = jdbc.queryForObject(
                "SELECT count(*) FROM jublawoma.donation" + where, Long.class, params.toArray());
        params.add(spec.size());
        params.add(spec.page() * spec.size());
        var items = jdbc.query(
                "SELECT " + COLUMNS + " FROM jublawoma.donation" + where
                        + " ORDER BY " + spec.orderBy() + " LIMIT ? OFFSET ?",
                DonationAdminService::map, params.toArray());
        return JublawomaAdminSupport.paged(items, spec, total == null ? 0 : total);
    }

    @Transactional(readOnly = true)
    public DonationResponse get(UUID id) {
        return find(id).orElseThrow(() -> JublawomaAdminSupport.notFound("Donation not found"));
    }

    @Transactional
    public DonationResponse create(DonationInput input) {
        var values = validated(input);
        var id = UUID.randomUUID();
        var now = JublawomaAdminSupport.now();
        try {
            jdbc.update("""
                    INSERT INTO jublawoma.donation (
                        id, title, description, contact, starts_at, ends_at, created_at, updated_at
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    id, values.title, values.description, values.contact,
                    values.startsAt, values.endsAt, now, now);
        } catch (DataIntegrityViolationException exception) {
            JublawomaAdminSupport.translateIntegrity(exception);
        }
        return get(id);
    }

    @Transactional
    public DonationResponse update(UUID id, DonationInput input, String expectedUpdatedAt) {
        var values = validated(input);
        var expected = JublawomaAdminSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        int updated;
        try {
            updated = jdbc.update("""
                    UPDATE jublawoma.donation
                    SET title = ?, description = ?, contact = ?, starts_at = ?, ends_at = ?, updated_at = ?
                    WHERE id = ? AND updated_at = ?
                    """,
                    values.title, values.description, values.contact,
                    values.startsAt, values.endsAt, JublawomaAdminSupport.now(), id, expected);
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
        if (jdbc.update("DELETE FROM jublawoma.donation WHERE id = ?", id) == 0) {
            throw JublawomaAdminSupport.notFound("Donation not found");
        }
    }

    private Validated validated(DonationInput input) {
        var startsAt = JublawomaAdminSupport.parseTimestamp(input.startsAt(), "startsAt");
        var endsAt = JublawomaAdminSupport.parseTimestamp(input.endsAt(), "endsAt");
        JublawomaAdminSupport.requireTimestampRange(startsAt, endsAt);
        return new Validated(input.title(), input.description(), input.contact(), startsAt, endsAt);
    }

    private RuntimeException miss(UUID id) {
        if (find(id).isEmpty()) {
            return JublawomaAdminSupport.notFound("Donation not found");
        }
        return JublawomaAdminSupport.conflict();
    }

    private java.util.Optional<DonationResponse> find(UUID id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM jublawoma.donation WHERE id = ?",
                DonationAdminService::map, id).stream().findFirst();
    }

    private static DonationResponse map(ResultSet resultSet, int row) throws SQLException {
        return new DonationResponse(
                resultSet.getObject("id", UUID.class).toString(),
                resultSet.getString("title"),
                resultSet.getString("description"),
                resultSet.getString("contact"),
                JublawomaAdminSupport.timestamp(resultSet.getObject("starts_at", OffsetDateTime.class)),
                JublawomaAdminSupport.timestamp(resultSet.getObject("ends_at", OffsetDateTime.class)),
                JublawomaAdminSupport.timestamp(resultSet.getObject("created_at", OffsetDateTime.class)),
                JublawomaAdminSupport.timestamp(resultSet.getObject("updated_at", OffsetDateTime.class)));
    }

    private record Validated(
            String title,
            String description,
            String contact,
            OffsetDateTime startsAt,
            OffsetDateTime endsAt) {
    }
}
