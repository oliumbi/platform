package ch.oliumbi.platform.jublawoma.stories;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.jublawoma.admin.JublawomaAdminSupport;
import ch.oliumbi.platform.jublawoma.stories.StoryImageModels.StoryImageInput;
import ch.oliumbi.platform.jublawoma.stories.StoryImageModels.StoryImageResponse;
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
public class StoryImageAdminService {

    private static final String SITE = "jublawoma";
    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "created_at",
            "updatedAt", "updated_at",
            "description", "description",
            "storyId", "story_id",
            "imageId", "image_id");
    private static final String COLUMNS = "story_id, image_id, description, created_at, updated_at";

    private final JdbcTemplate jdbc;
    private final AssetsService images;

    public StoryImageAdminService(JdbcTemplate jdbc, AssetsService images) {
        this.jdbc = jdbc;
        this.images = images;
    }

    @Transactional(readOnly = true)
    public PagedModel<StoryImageResponse> list(String storyId,
                                               String page,
                                               String size,
                                               String search,
                                               String sort) {
        var parent = JublawomaAdminSupport.parseUuid(storyId, "storyId");
        var spec = JublawomaAdminSupport.page(page, size, search, sort, SORTS, "createdAt", true,
                "story_id ASC, image_id ASC");
        var where = new StringBuilder(" WHERE story_id = ?");
        var params = new ArrayList<Object>();
        params.add(parent);
        if (!spec.search().isEmpty()) {
            where.append(" AND description ILIKE ? ESCAPE '\\'");
            params.add(JublawomaAdminSupport.likePattern(spec.search()));
        }
        var total = jdbc.queryForObject(
                "SELECT count(*) FROM jublawoma.story_image" + where, Long.class, params.toArray());
        params.add(spec.size());
        params.add(spec.page() * spec.size());
        var items = jdbc.query(
                "SELECT " + COLUMNS + " FROM jublawoma.story_image" + where
                        + " ORDER BY " + spec.orderBy() + " LIMIT ? OFFSET ?",
                StoryImageAdminService::map, params.toArray());
        return JublawomaAdminSupport.paged(items, spec, total == null ? 0 : total);
    }

    @Transactional(readOnly = true)
    public StoryImageResponse get(UUID storyId, UUID imageId) {
        return find(storyId, imageId)
                .orElseThrow(() -> JublawomaAdminSupport.notFound("Story image not found"));
    }

    @Transactional
    public StoryImageResponse create(StoryImageInput input) {
        var storyId = JublawomaAdminSupport.parseUuid(input.storyId(), "storyId");
        var imageId = JublawomaAdminSupport.parseUuid(input.imageId(), "imageId");
        requireStory(storyId);
        images.requireImage(imageId, SITE);
        var now = JublawomaAdminSupport.now();
        try {
            jdbc.update("""
                    INSERT INTO jublawoma.story_image (story_id, image_id, description, created_at, updated_at)
                    VALUES (?, ?, ?, ?, ?)
                    """, storyId, imageId, input.description(), now, now);
        } catch (DataIntegrityViolationException exception) {
            JublawomaAdminSupport.translateIntegrity(exception);
        }
        return get(storyId, imageId);
    }

    @Transactional
    public StoryImageResponse update(UUID storyId,
                                     UUID imageId,
                                     StoryImageInput input,
                                     String expectedUpdatedAt) {
        var inputStoryId = JublawomaAdminSupport.parseUuid(input.storyId(), "storyId");
        var inputImageId = JublawomaAdminSupport.parseUuid(input.imageId(), "imageId");
        if (!storyId.equals(inputStoryId) || !imageId.equals(inputImageId)) {
            throw JublawomaAdminSupport.validation("Key does not match the identity columns of jublawoma.story_image");
        }
        images.requireImage(imageId, SITE);
        var expected = JublawomaAdminSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        int updated;
        try {
            updated = jdbc.update("""
                    UPDATE jublawoma.story_image
                    SET description = ?, updated_at = ?
                    WHERE story_id = ? AND image_id = ? AND updated_at = ?
                    """, input.description(), JublawomaAdminSupport.now(), storyId, imageId, expected);
        } catch (DataIntegrityViolationException exception) {
            JublawomaAdminSupport.translateIntegrity(exception);
            return null;
        }
        if (updated == 0) {
            throw miss(storyId, imageId);
        }
        return get(storyId, imageId);
    }

    @Transactional
    public void delete(UUID storyId, UUID imageId) {
        if (jdbc.update("DELETE FROM jublawoma.story_image WHERE story_id = ? AND image_id = ?",
                storyId, imageId) == 0) {
            throw JublawomaAdminSupport.notFound("Story image not found");
        }
    }

    private void requireStory(UUID storyId) {
        var found = jdbc.query("SELECT 1 FROM jublawoma.story WHERE id = ?",
                (resultSet, row) -> 1, storyId);
        if (found.isEmpty()) {
            throw JublawomaAdminSupport.notFound("Story not found");
        }
    }

    private RuntimeException miss(UUID storyId, UUID imageId) {
        if (find(storyId, imageId).isEmpty()) {
            return JublawomaAdminSupport.notFound("Story image not found");
        }
        return JublawomaAdminSupport.conflict();
    }

    private java.util.Optional<StoryImageResponse> find(UUID storyId, UUID imageId) {
        return jdbc.query(
                "SELECT " + COLUMNS + " FROM jublawoma.story_image WHERE story_id = ? AND image_id = ?",
                StoryImageAdminService::map, storyId, imageId).stream().findFirst();
    }

    private static StoryImageResponse map(ResultSet resultSet, int row) throws SQLException {
        return new StoryImageResponse(
                resultSet.getObject("story_id", UUID.class).toString(),
                resultSet.getObject("image_id", UUID.class).toString(),
                resultSet.getString("description"),
                JublawomaAdminSupport.timestamp(resultSet.getObject("created_at", OffsetDateTime.class)),
                JublawomaAdminSupport.timestamp(resultSet.getObject("updated_at", OffsetDateTime.class)));
    }
}
