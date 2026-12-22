package ch.oliumbi.platform.unclet.inquiries;

import ch.oliumbi.platform.unclet.admin.UncletAdminSupport;
import ch.oliumbi.platform.unclet.inquiries.InquiryModels.InquiryInput;
import ch.oliumbi.platform.unclet.inquiries.InquiryModels.InquiryResponse;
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
public class InquiryAdminService {

    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "created_at",
            "updatedAt", "updated_at",
            "name", "name",
            "status", "status",
            "email", "email",
            "id", "id");
    private static final String COLUMNS = """
            id, status, name, email, phone, event_on, location, guest_count, note, submission_id,
            created_at, updated_at
            """;

    private final JdbcTemplate jdbc;

    public InquiryAdminService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public PagedModel<InquiryResponse> list(String page, String size, String search, String sort) {
        var spec = UncletAdminSupport.page(page, size, search, sort, SORTS, "createdAt", true, "id ASC");
        var where = spec.search().isEmpty() ? "" : " WHERE name ILIKE ? ESCAPE '\\'";
        var params = new ArrayList<Object>();
        if (!spec.search().isEmpty()) {
            params.add(UncletAdminSupport.likePattern(spec.search()));
        }
        var total = jdbc.queryForObject(
                "SELECT count(*) FROM unclet.inquiry" + where, Long.class, params.toArray());
        params.add(spec.size());
        params.add(spec.page() * spec.size());
        var items = jdbc.query(
                "SELECT " + COLUMNS + " FROM unclet.inquiry" + where
                        + " ORDER BY " + spec.orderBy() + " LIMIT ? OFFSET ?",
                InquiryAdminService::map, params.toArray());
        return UncletAdminSupport.paged(items, spec, total == null ? 0 : total);
    }

    @Transactional(readOnly = true)
    public InquiryResponse get(UUID id) {
        return find(id).orElseThrow(() -> UncletAdminSupport.notFound("Inquiry not found"));
    }

    @Transactional
    public InquiryResponse update(UUID id, InquiryInput input, String expectedUpdatedAt) {
        var expected = UncletAdminSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        int updated;
        try {
            updated = jdbc.update("""
                    UPDATE unclet.inquiry
                    SET status = ?, updated_at = ?
                    WHERE id = ? AND updated_at = ?
                    """, input.status(), UncletAdminSupport.now(), id, expected);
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
        if (jdbc.update("DELETE FROM unclet.inquiry WHERE id = ?", id) == 0) {
            throw UncletAdminSupport.notFound("Inquiry not found");
        }
    }

    private RuntimeException miss(UUID id) {
        if (find(id).isEmpty()) {
            return UncletAdminSupport.notFound("Inquiry not found");
        }
        return UncletAdminSupport.conflict();
    }

    private java.util.Optional<InquiryResponse> find(UUID id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM unclet.inquiry WHERE id = ?",
                InquiryAdminService::map, id).stream().findFirst();
    }

    private static InquiryResponse map(ResultSet resultSet, int row) throws SQLException {
        var eventOn = resultSet.getObject("event_on", LocalDate.class);
        var guestCount = resultSet.getObject("guest_count", Integer.class);
        var submissionId = resultSet.getObject("submission_id", UUID.class);
        return new InquiryResponse(
                resultSet.getObject("id", UUID.class).toString(),
                resultSet.getString("status"),
                resultSet.getString("name"),
                resultSet.getString("email"),
                resultSet.getString("phone"),
                UncletAdminSupport.date(eventOn),
                resultSet.getString("location"),
                guestCount,
                resultSet.getString("note"),
                submissionId == null ? null : submissionId.toString(),
                UncletAdminSupport.timestamp(resultSet.getObject("created_at", OffsetDateTime.class)),
                UncletAdminSupport.timestamp(resultSet.getObject("updated_at", OffsetDateTime.class)));
    }
}
