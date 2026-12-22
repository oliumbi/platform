package ch.oliumbi.platform.unclet.showcases;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.unclet.admin.UncletAdminSupport;
import ch.oliumbi.platform.unclet.showcases.ShowcaseImageModels.ShowcaseImageInput;
import ch.oliumbi.platform.unclet.showcases.ShowcaseImageModels.ShowcaseImageResponse;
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
public class ShowcaseImageAdminService {

    private static final String SITE = "unclet";
    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "created_at",
            "updatedAt", "updated_at",
            "description", "description",
            "showcaseId", "showcase_id",
            "imageId", "image_id");
    private static final String COLUMNS = "showcase_id, image_id, description, created_at, updated_at";

    private final JdbcTemplate jdbc;
    private final AssetsService images;

    public ShowcaseImageAdminService(JdbcTemplate jdbc, AssetsService images) {
        this.jdbc = jdbc;
        this.images = images;
    }

    @Transactional(readOnly = true)
    public PagedModel<ShowcaseImageResponse> list(String showcaseId,
                                                  String page,
                                                  String size,
                                                  String search,
                                                  String sort) {
        var parent = UncletAdminSupport.parseUuid(showcaseId, "showcaseId");
        var spec = UncletAdminSupport.page(page, size, search, sort, SORTS, "createdAt", true,
                "showcase_id ASC, image_id ASC");
        var where = new StringBuilder(" WHERE showcase_id = ?");
        var params = new ArrayList<Object>();
        params.add(parent);
        if (!spec.search().isEmpty()) {
            where.append(" AND description ILIKE ? ESCAPE '\\'");
            params.add(UncletAdminSupport.likePattern(spec.search()));
        }
        var total = jdbc.queryForObject(
                "SELECT count(*) FROM unclet.showcase_image" + where, Long.class, params.toArray());
        params.add(spec.size());
        params.add(spec.page() * spec.size());
        var items = jdbc.query(
                "SELECT " + COLUMNS + " FROM unclet.showcase_image" + where
                        + " ORDER BY " + spec.orderBy() + " LIMIT ? OFFSET ?",
                ShowcaseImageAdminService::map, params.toArray());
        return UncletAdminSupport.paged(items, spec, total == null ? 0 : total);
    }

    @Transactional(readOnly = true)
    public ShowcaseImageResponse get(UUID showcaseId, UUID imageId) {
        return find(showcaseId, imageId)
                .orElseThrow(() -> UncletAdminSupport.notFound("Showcase image not found"));
    }

    @Transactional
    public ShowcaseImageResponse create(ShowcaseImageInput input) {
        var showcaseId = UncletAdminSupport.parseUuid(input.showcaseId(), "showcaseId");
        var imageId = UncletAdminSupport.parseUuid(input.imageId(), "imageId");
        requireShowcase(showcaseId);
        images.requireImage(imageId, SITE);
        var now = UncletAdminSupport.now();
        try {
            jdbc.update("""
                    INSERT INTO unclet.showcase_image (showcase_id, image_id, description, created_at, updated_at)
                    VALUES (?, ?, ?, ?, ?)
                    """, showcaseId, imageId, input.description(), now, now);
        } catch (DataIntegrityViolationException exception) {
            UncletAdminSupport.translateIntegrity(exception);
        }
        return get(showcaseId, imageId);
    }

    @Transactional
    public ShowcaseImageResponse update(UUID showcaseId,
                                        UUID imageId,
                                        ShowcaseImageInput input,
                                        String expectedUpdatedAt) {
        var inputShowcaseId = UncletAdminSupport.parseUuid(input.showcaseId(), "showcaseId");
        var inputImageId = UncletAdminSupport.parseUuid(input.imageId(), "imageId");
        if (!showcaseId.equals(inputShowcaseId) || !imageId.equals(inputImageId)) {
            throw UncletAdminSupport.validation("Key does not match the identity columns of unclet.showcase_image");
        }
        images.requireImage(imageId, SITE);
        var expected = UncletAdminSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        int updated;
        try {
            updated = jdbc.update("""
                    UPDATE unclet.showcase_image
                    SET description = ?, updated_at = ?
                    WHERE showcase_id = ? AND image_id = ? AND updated_at = ?
                    """, input.description(), UncletAdminSupport.now(), showcaseId, imageId, expected);
        } catch (DataIntegrityViolationException exception) {
            UncletAdminSupport.translateIntegrity(exception);
            return null;
        }
        if (updated == 0) {
            throw miss(showcaseId, imageId);
        }
        return get(showcaseId, imageId);
    }

    @Transactional
    public void delete(UUID showcaseId, UUID imageId) {
        if (jdbc.update("DELETE FROM unclet.showcase_image WHERE showcase_id = ? AND image_id = ?",
                showcaseId, imageId) == 0) {
            throw UncletAdminSupport.notFound("Showcase image not found");
        }
    }

    private void requireShowcase(UUID showcaseId) {
        var found = jdbc.query("SELECT 1 FROM unclet.showcase WHERE id = ?",
                (resultSet, row) -> 1, showcaseId);
        if (found.isEmpty()) {
            throw UncletAdminSupport.notFound("Showcase not found");
        }
    }

    private RuntimeException miss(UUID showcaseId, UUID imageId) {
        if (find(showcaseId, imageId).isEmpty()) {
            return UncletAdminSupport.notFound("Showcase image not found");
        }
        return UncletAdminSupport.conflict();
    }

    private java.util.Optional<ShowcaseImageResponse> find(UUID showcaseId, UUID imageId) {
        return jdbc.query(
                "SELECT " + COLUMNS + " FROM unclet.showcase_image WHERE showcase_id = ? AND image_id = ?",
                ShowcaseImageAdminService::map, showcaseId, imageId).stream().findFirst();
    }

    private static ShowcaseImageResponse map(ResultSet resultSet, int row) throws SQLException {
        return new ShowcaseImageResponse(
                resultSet.getObject("showcase_id", UUID.class).toString(),
                resultSet.getObject("image_id", UUID.class).toString(),
                resultSet.getString("description"),
                UncletAdminSupport.timestamp(resultSet.getObject("created_at", OffsetDateTime.class)),
                UncletAdminSupport.timestamp(resultSet.getObject("updated_at", OffsetDateTime.class)));
    }
}
