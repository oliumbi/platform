package ch.oliumbi.platform.zelglihof.inquiries;

import ch.oliumbi.platform.zelglihof.admin.ZelglihofAdminSupport;
import ch.oliumbi.platform.zelglihof.inquiries.InquiryAdminModels.InquiryInput;
import ch.oliumbi.platform.zelglihof.inquiries.InquiryAdminModels.InquiryResponse;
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
public class ZelglihofInquiryAdminService {

    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "created_at",
            "updatedAt", "updated_at",
            "name", "name",
            "status", "status",
            "subject", "subject",
            "email", "email",
            "id", "id");
    private static final String COLUMNS = """
            id, status, subject, name, phone, email, message, submission_id, created_at, updated_at
            """;

    private final JdbcTemplate jdbc;

    public ZelglihofInquiryAdminService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public PagedModel<InquiryResponse> list(String page, String size, String search, String sort) {
        var spec = ZelglihofAdminSupport.page(page, size, search, sort, SORTS, "createdAt", true, "id ASC");
        var where = spec.search().isEmpty() ? "" : " WHERE name ILIKE ? ESCAPE '\\'";
        var params = new ArrayList<Object>();
        if (!spec.search().isEmpty()) {
            params.add(ZelglihofAdminSupport.likePattern(spec.search()));
        }
        var total = jdbc.queryForObject(
                "SELECT count(*) FROM zelglihof.inquiry" + where, Long.class, params.toArray());
        params.add(spec.size());
        params.add(spec.page() * spec.size());
        var items = jdbc.query(
                "SELECT " + COLUMNS + " FROM zelglihof.inquiry" + where
                        + " ORDER BY " + spec.orderBy() + " LIMIT ? OFFSET ?",
                ZelglihofInquiryAdminService::map, params.toArray());
        return ZelglihofAdminSupport.paged(items, spec, total == null ? 0 : total);
    }

    @Transactional(readOnly = true)
    public InquiryResponse get(UUID id) {
        return find(id).orElseThrow(() -> ZelglihofAdminSupport.notFound("Inquiry not found"));
    }

    @Transactional
    public InquiryResponse update(UUID id, InquiryInput input, String expectedUpdatedAt) {
        var expected = ZelglihofAdminSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        int updated;
        try {
            updated = jdbc.update("""
                    UPDATE zelglihof.inquiry
                    SET status = ?,
                        updated_at = GREATEST(statement_timestamp(), updated_at + interval '1 microsecond')
                    WHERE id = ? AND updated_at = ?
                    """, input.status(), id, expected);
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
        if (jdbc.update("DELETE FROM zelglihof.inquiry WHERE id = ?", id) == 0) {
            throw ZelglihofAdminSupport.notFound("Inquiry not found");
        }
    }

    private RuntimeException miss(UUID id) {
        if (find(id).isEmpty()) {
            return ZelglihofAdminSupport.notFound("Inquiry not found");
        }
        return ZelglihofAdminSupport.conflict();
    }

    private java.util.Optional<InquiryResponse> find(UUID id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM zelglihof.inquiry WHERE id = ?",
                ZelglihofInquiryAdminService::map, id).stream().findFirst();
    }

    private static InquiryResponse map(ResultSet resultSet, int row) throws SQLException {
        var submissionId = resultSet.getObject("submission_id", UUID.class);
        return new InquiryResponse(
                resultSet.getObject("id", UUID.class).toString(),
                resultSet.getString("status"),
                resultSet.getString("subject"),
                resultSet.getString("name"),
                resultSet.getString("phone"),
                resultSet.getString("email"),
                resultSet.getString("message"),
                ZelglihofAdminSupport.uuid(submissionId),
                ZelglihofAdminSupport.timestamp(resultSet.getObject("created_at", OffsetDateTime.class)),
                ZelglihofAdminSupport.timestamp(resultSet.getObject("updated_at", OffsetDateTime.class)));
    }
}
