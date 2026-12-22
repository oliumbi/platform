package ch.oliumbi.platform.zelglihof.articles;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.zelglihof.admin.ZelglihofAdminSupport;
import ch.oliumbi.platform.zelglihof.articles.ArticleImageAdminModels.ArticleImageInput;
import ch.oliumbi.platform.zelglihof.articles.ArticleImageAdminModels.ArticleImageResponse;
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
public class ArticleImageAdminService {

    private static final String SITE = "zelglihof";
    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "created_at",
            "updatedAt", "updated_at",
            "description", "description",
            "articleId", "article_id",
            "imageId", "image_id");
    private static final String COLUMNS = "article_id, image_id, description, created_at, updated_at";

    private final JdbcTemplate jdbc;
    private final AssetsService images;

    public ArticleImageAdminService(JdbcTemplate jdbc, AssetsService images) {
        this.jdbc = jdbc;
        this.images = images;
    }

    @Transactional(readOnly = true)
    public PagedModel<ArticleImageResponse> list(String articleId,
                                                 String page,
                                                 String size,
                                                 String search,
                                                 String sort) {
        var parent = ZelglihofAdminSupport.parseUuid(articleId, "articleId");
        var spec = ZelglihofAdminSupport.page(page, size, search, sort, SORTS, "createdAt", true,
                "article_id ASC, image_id ASC");
        var where = new StringBuilder(" WHERE article_id = ?");
        var params = new ArrayList<Object>();
        params.add(parent);
        if (!spec.search().isEmpty()) {
            where.append(" AND description ILIKE ? ESCAPE '\\'");
            params.add(ZelglihofAdminSupport.likePattern(spec.search()));
        }
        var total = jdbc.queryForObject(
                "SELECT count(*) FROM zelglihof.article_image" + where, Long.class, params.toArray());
        params.add(spec.size());
        params.add(spec.page() * spec.size());
        var items = jdbc.query(
                "SELECT " + COLUMNS + " FROM zelglihof.article_image" + where
                        + " ORDER BY " + spec.orderBy() + " LIMIT ? OFFSET ?",
                ArticleImageAdminService::map, params.toArray());
        return ZelglihofAdminSupport.paged(items, spec, total == null ? 0 : total);
    }

    @Transactional(readOnly = true)
    public ArticleImageResponse get(UUID articleId, UUID imageId) {
        return find(articleId, imageId)
                .orElseThrow(() -> ZelglihofAdminSupport.notFound("Article image not found"));
    }

    @Transactional
    public ArticleImageResponse create(ArticleImageInput input) {
        var articleId = ZelglihofAdminSupport.parseUuid(input.articleId(), "articleId");
        var imageId = ZelglihofAdminSupport.parseUuid(input.imageId(), "imageId");
        requireArticle(articleId);
        images.requireImage(imageId, SITE);
        var now = ZelglihofAdminSupport.now();
        try {
            jdbc.update("""
                    INSERT INTO zelglihof.article_image (article_id, image_id, description, created_at, updated_at)
                    VALUES (?, ?, ?, ?, ?)
                    """, articleId, imageId, input.description(), now, now);
        } catch (DataIntegrityViolationException exception) {
            ZelglihofAdminSupport.translateIntegrity(exception);
        }
        return get(articleId, imageId);
    }

    @Transactional
    public ArticleImageResponse update(UUID articleId,
                                       UUID imageId,
                                       ArticleImageInput input,
                                       String expectedUpdatedAt) {
        var inputArticleId = ZelglihofAdminSupport.parseUuid(input.articleId(), "articleId");
        var inputImageId = ZelglihofAdminSupport.parseUuid(input.imageId(), "imageId");
        if (!articleId.equals(inputArticleId) || !imageId.equals(inputImageId)) {
            throw ZelglihofAdminSupport.validation(
                    "Key does not match the identity columns of zelglihof.article_image");
        }
        images.requireImage(imageId, SITE);
        var expected = ZelglihofAdminSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        int updated;
        try {
            updated = jdbc.update("""
                    UPDATE zelglihof.article_image
                    SET description = ?,
                        updated_at = GREATEST(statement_timestamp(), updated_at + interval '1 microsecond')
                    WHERE article_id = ? AND image_id = ? AND updated_at = ?
                    """, input.description(), articleId, imageId, expected);
        } catch (DataIntegrityViolationException exception) {
            ZelglihofAdminSupport.translateIntegrity(exception);
            return null;
        }
        if (updated == 0) {
            throw miss(articleId, imageId);
        }
        return get(articleId, imageId);
    }

    @Transactional
    public void delete(UUID articleId, UUID imageId) {
        if (jdbc.update("DELETE FROM zelglihof.article_image WHERE article_id = ? AND image_id = ?",
                articleId, imageId) == 0) {
            throw ZelglihofAdminSupport.notFound("Article image not found");
        }
    }

    private void requireArticle(UUID articleId) {
        var found = jdbc.query("SELECT 1 FROM zelglihof.article WHERE id = ?",
                (resultSet, row) -> 1, articleId);
        if (found.isEmpty()) {
            throw ZelglihofAdminSupport.notFound("Article not found");
        }
    }

    private RuntimeException miss(UUID articleId, UUID imageId) {
        if (find(articleId, imageId).isEmpty()) {
            return ZelglihofAdminSupport.notFound("Article image not found");
        }
        return ZelglihofAdminSupport.conflict();
    }

    private java.util.Optional<ArticleImageResponse> find(UUID articleId, UUID imageId) {
        return jdbc.query(
                "SELECT " + COLUMNS + " FROM zelglihof.article_image WHERE article_id = ? AND image_id = ?",
                ArticleImageAdminService::map, articleId, imageId).stream().findFirst();
    }

    private static ArticleImageResponse map(ResultSet resultSet, int row) throws SQLException {
        return new ArticleImageResponse(
                resultSet.getObject("article_id", UUID.class).toString(),
                resultSet.getObject("image_id", UUID.class).toString(),
                resultSet.getString("description"),
                ZelglihofAdminSupport.timestamp(resultSet.getObject("created_at", OffsetDateTime.class)),
                ZelglihofAdminSupport.timestamp(resultSet.getObject("updated_at", OffsetDateTime.class)));
    }
}
