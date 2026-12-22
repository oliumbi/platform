package ch.oliumbi.platform.zelglihof.articles;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.shared.studio.StudioSupport;
import ch.oliumbi.platform.zelglihof.articles.ArticleImageStudioModels.ArticleImageInput;
import ch.oliumbi.platform.zelglihof.articles.ArticleImageStudioModels.ArticleImageResponse;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ArticleImageStudioService {

    private static final String SITE = "zelglihof";
    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "createdAt",
            "updatedAt", "updatedAt",
            "description", "description",
            "articleId", "id.articleId",
            "imageId", "id.imageId");

    private final ArticleImageRepository articleImages;
    private final ArticleRepository articles;
    private final AssetsService images;

    public ArticleImageStudioService(ArticleImageRepository articleImages,
                                     ArticleRepository articles,
                                     AssetsService images) {
        this.articleImages = articleImages;
        this.articles = articles;
        this.images = images;
    }

    @Transactional(readOnly = true)
    public PagedModel<ArticleImageResponse> list(String articleId,
                                                 String page,
                                                 String size,
                                                 String search,
                                                 String sort) {
        var parent = StudioSupport.parseUuid(articleId, "articleId");
        var pageRequest = StudioSupport.pageRequest(page, size, sort, SORTS, "createdAt", true, "id.articleId");
        var searchValue = StudioSupport.search(search);
        var result = articleImages.findAll(scopeSpec(parent, searchValue), pageRequest);
        return new PagedModel<>(result.map(ArticleImageStudioService::response));
    }

    @Transactional(readOnly = true)
    public ArticleImageResponse get(UUID articleId, UUID imageId) {
        return articleImages.findById(new ArticleImageId(articleId, imageId))
                .map(ArticleImageStudioService::response)
                .orElseThrow(() -> StudioSupport.notFound("Article image not found"));
    }

    @Transactional
    public ArticleImageResponse create(ArticleImageInput input) {
        var articleId = StudioSupport.parseUuid(input.articleId(), "articleId");
        var imageId = StudioSupport.parseUuid(input.imageId(), "imageId");
        if (!articles.existsById(articleId)) {
            throw StudioSupport.notFound("Article not found");
        }
        images.requireImage(imageId, SITE);
        var now = StudioSupport.now();
        var entity = new ArticleImageEntity(
                new ArticleImageId(articleId, imageId),
                input.description(),
                now,
                now);
        return response(save(entity));
    }

    @Transactional
    public ArticleImageResponse update(UUID articleId,
                                       UUID imageId,
                                       ArticleImageInput input,
                                       String expectedUpdatedAt) {
        var inputArticleId = StudioSupport.parseUuid(input.articleId(), "articleId");
        var inputImageId = StudioSupport.parseUuid(input.imageId(), "imageId");
        if (!articleId.equals(inputArticleId) || !imageId.equals(inputImageId)) {
            throw StudioSupport.validation(
                    "Key does not match the identity columns of zelglihof.article_image");
        }
        images.requireImage(imageId, SITE);
        var expected = StudioSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        var entity = articleImages.findLocked(articleId, imageId)
                .orElseThrow(() -> StudioSupport.notFound("Article image not found"));
        if (!StudioSupport.sameInstant(entity.getUpdatedAt(), expected)) {
            throw StudioSupport.conflict();
        }
        entity.updateDescription(input.description(), StudioSupport.nextTimestamp(entity.getUpdatedAt()));
        return response(save(entity));
    }

    @Transactional
    public void delete(UUID articleId, UUID imageId) {
        var entity = articleImages.findById(new ArticleImageId(articleId, imageId))
                .orElseThrow(() -> StudioSupport.notFound("Article image not found"));
        articleImages.delete(entity);
    }

    private ArticleImageEntity save(ArticleImageEntity entity) {
        try {
            return articleImages.saveAndFlush(entity);
        } catch (DataIntegrityViolationException exception) {
            StudioSupport.translateIntegrity(exception);
            return entity;
        }
    }

    private static Specification<ArticleImageEntity> scopeSpec(UUID articleId, String search) {
        return (root, query, builder) -> {
            var scoped = builder.equal(root.get("id").get("articleId"), articleId);
            if (search.isEmpty()) {
                return scoped;
            }
            var matches = builder.like(
                    builder.lower(root.get("description")),
                    StudioSupport.likePattern(search).toLowerCase(Locale.ROOT),
                    '\\');
            return builder.and(scoped, matches);
        };
    }

    private static ArticleImageResponse response(ArticleImageEntity entity) {
        return new ArticleImageResponse(
                StudioSupport.uuid(entity.getId().getArticleId()),
                StudioSupport.uuid(entity.getId().getImageId()),
                entity.getDescription(),
                StudioSupport.timestamp(entity.getCreatedAt()),
                StudioSupport.timestamp(entity.getUpdatedAt()));
    }
}
