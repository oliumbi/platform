package ch.oliumbi.platform.jublawoma.members;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.jublawoma.admin.JublawomaAdminSupport;
import ch.oliumbi.platform.jublawoma.members.MemberModels.MemberInput;
import ch.oliumbi.platform.jublawoma.members.MemberModels.MemberResponse;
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
public class MemberAdminService {

    private static final String SITE = "jublawoma";
    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "created_at",
            "updatedAt", "updated_at",
            "name", "name",
            "groupName", "group_name",
            "id", "id");
    private static final String COLUMNS = "id, name, leadership, image_id, group_name, created_at, updated_at";

    private final JdbcTemplate jdbc;
    private final AssetsService images;

    public MemberAdminService(JdbcTemplate jdbc, AssetsService images) {
        this.jdbc = jdbc;
        this.images = images;
    }

    @Transactional(readOnly = true)
    public PagedModel<MemberResponse> list(String page, String size, String search, String sort) {
        var spec = JublawomaAdminSupport.page(page, size, search, sort, SORTS, "createdAt", true, "id ASC");
        var where = spec.search().isEmpty() ? "" : " WHERE name ILIKE ? ESCAPE '\\'";
        var params = new ArrayList<Object>();
        if (!spec.search().isEmpty()) {
            params.add(JublawomaAdminSupport.likePattern(spec.search()));
        }
        var total = jdbc.queryForObject(
                "SELECT count(*) FROM jublawoma.member" + where, Long.class, params.toArray());
        params.add(spec.size());
        params.add(spec.page() * spec.size());
        var items = jdbc.query(
                "SELECT " + COLUMNS + " FROM jublawoma.member" + where
                        + " ORDER BY " + spec.orderBy() + " LIMIT ? OFFSET ?",
                MemberAdminService::map, params.toArray());
        return JublawomaAdminSupport.paged(items, spec, total == null ? 0 : total);
    }

    @Transactional(readOnly = true)
    public MemberResponse get(UUID id) {
        return find(id).orElseThrow(() -> JublawomaAdminSupport.notFound("Member not found"));
    }

    @Transactional
    public MemberResponse create(MemberInput input) {
        var values = validated(input);
        var id = UUID.randomUUID();
        var now = JublawomaAdminSupport.now();
        try {
            jdbc.update("""
                    INSERT INTO jublawoma.member (
                        id, name, leadership, image_id, group_name, created_at, updated_at
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """,
                    id, values.name, values.leadership, values.imageId, values.groupName, now, now);
        } catch (DataIntegrityViolationException exception) {
            JublawomaAdminSupport.translateIntegrity(exception);
        }
        return get(id);
    }

    @Transactional
    public MemberResponse update(UUID id, MemberInput input, String expectedUpdatedAt) {
        var values = validated(input);
        var expected = JublawomaAdminSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        int updated;
        try {
            updated = jdbc.update("""
                    UPDATE jublawoma.member
                    SET name = ?, leadership = ?, image_id = ?, group_name = ?, updated_at = ?
                    WHERE id = ? AND updated_at = ?
                    """,
                    values.name, values.leadership, values.imageId, values.groupName,
                    JublawomaAdminSupport.now(), id, expected);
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
        if (jdbc.update("DELETE FROM jublawoma.member WHERE id = ?", id) == 0) {
            throw JublawomaAdminSupport.notFound("Member not found");
        }
    }

    private Validated validated(MemberInput input) {
        var imageId = JublawomaAdminSupport.parseOptionalUuid(input.imageId(), "imageId");
        if (imageId != null) {
            images.requireImage(imageId, SITE);
        }
        return new Validated(input.name(), Boolean.TRUE.equals(input.leadership()), imageId, input.groupName());
    }

    private RuntimeException miss(UUID id) {
        if (find(id).isEmpty()) {
            return JublawomaAdminSupport.notFound("Member not found");
        }
        return JublawomaAdminSupport.conflict();
    }

    private java.util.Optional<MemberResponse> find(UUID id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM jublawoma.member WHERE id = ?",
                MemberAdminService::map, id).stream().findFirst();
    }

    private static MemberResponse map(ResultSet resultSet, int row) throws SQLException {
        var imageId = resultSet.getObject("image_id", UUID.class);
        return new MemberResponse(
                resultSet.getObject("id", UUID.class).toString(),
                resultSet.getString("name"),
                resultSet.getBoolean("leadership"),
                imageId == null ? null : imageId.toString(),
                resultSet.getString("group_name"),
                JublawomaAdminSupport.timestamp(resultSet.getObject("created_at", OffsetDateTime.class)),
                JublawomaAdminSupport.timestamp(resultSet.getObject("updated_at", OffsetDateTime.class)));
    }

    private record Validated(String name, boolean leadership, UUID imageId, String groupName) {
    }
}
