package ch.oliumbi.platform.unclet.reviews;

import ch.oliumbi.platform.unclet.admin.UncletAdminSupport;
import ch.oliumbi.platform.unclet.reviews.ReviewModels.ReviewInput;
import ch.oliumbi.platform.unclet.reviews.ReviewModels.ReviewResponse;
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
public class ReviewAdminService {

    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "created_at",
            "updatedAt", "updated_at",
            "name", "name",
            "stars", "stars",
            "visible", "visible",
            "id", "id");
    private static final String COLUMNS = "id, stars, name, description, visible, created_at, updated_at";

    private final JdbcTemplate jdbc;

    public ReviewAdminService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public PagedModel<ReviewResponse> list(String page, String size, String search, String sort) {
        var spec = UncletAdminSupport.page(page, size, search, sort, SORTS, "createdAt", true, "id ASC");
        var where = spec.search().isEmpty() ? "" : " WHERE name ILIKE ? ESCAPE '\\'";
        var params = new ArrayList<Object>();
        if (!spec.search().isEmpty()) {
            params.add(UncletAdminSupport.likePattern(spec.search()));
        }
        var total = jdbc.queryForObject(
                "SELECT count(*) FROM unclet.review" + where, Long.class, params.toArray());
        params.add(spec.size());
        params.add(spec.page() * spec.size());
        var items = jdbc.query(
                "SELECT " + COLUMNS + " FROM unclet.review" + where
                        + " ORDER BY " + spec.orderBy() + " LIMIT ? OFFSET ?",
                ReviewAdminService::map, params.toArray());
        return UncletAdminSupport.paged(items, spec, total == null ? 0 : total);
    }

    @Transactional(readOnly = true)
    public ReviewResponse get(UUID id) {
        return find(id).orElseThrow(() -> UncletAdminSupport.notFound("Review not found"));
    }

    @Transactional
    public ReviewResponse create(ReviewInput input) {
        var id = UUID.randomUUID();
        var now = UncletAdminSupport.now();
        try {
            jdbc.update("""
                    INSERT INTO unclet.review (
                        id, stars, name, description, visible, submission_id, created_at, updated_at
                    )
                    VALUES (?, ?, ?, ?, ?, NULL, ?, ?)
                    """,
                    id, input.stars(), input.name(), input.description(),
                    Boolean.TRUE.equals(input.visible()), now, now);
        } catch (DataIntegrityViolationException exception) {
            UncletAdminSupport.translateIntegrity(exception);
        }
        return get(id);
    }

    @Transactional
    public ReviewResponse update(UUID id, ReviewInput input, String expectedUpdatedAt) {
        var expected = UncletAdminSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        int updated;
        try {
            updated = jdbc.update("""
                    UPDATE unclet.review
                    SET stars = ?, name = ?, description = ?, visible = ?, updated_at = ?
                    WHERE id = ? AND updated_at = ?
                    """,
                    input.stars(), input.name(), input.description(), Boolean.TRUE.equals(input.visible()),
                    UncletAdminSupport.now(), id, expected);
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
        if (jdbc.update("DELETE FROM unclet.review WHERE id = ?", id) == 0) {
            throw UncletAdminSupport.notFound("Review not found");
        }
    }

    private RuntimeException miss(UUID id) {
        if (find(id).isEmpty()) {
            return UncletAdminSupport.notFound("Review not found");
        }
        return UncletAdminSupport.conflict();
    }

    private java.util.Optional<ReviewResponse> find(UUID id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM unclet.review WHERE id = ?",
                ReviewAdminService::map, id).stream().findFirst();
    }

    private static ReviewResponse map(ResultSet resultSet, int row) throws SQLException {
        return new ReviewResponse(
                resultSet.getObject("id", UUID.class).toString(),
                resultSet.getInt("stars"),
                resultSet.getString("name"),
                resultSet.getString("description"),
                resultSet.getBoolean("visible"),
                UncletAdminSupport.timestamp(resultSet.getObject("created_at", OffsetDateTime.class)),
                UncletAdminSupport.timestamp(resultSet.getObject("updated_at", OffsetDateTime.class)));
    }
}
