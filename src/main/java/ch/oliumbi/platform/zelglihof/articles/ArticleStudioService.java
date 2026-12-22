package ch.oliumbi.platform.zelglihof.articles;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.shared.studio.StudioSupport;
import ch.oliumbi.platform.zelglihof.articles.ArticleStudioModels.ArticleInput;
import ch.oliumbi.platform.zelglihof.articles.ArticleStudioModels.ArticleResponse;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ArticleStudioService {

    private static final String SITE = "zelglihof";
    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "createdAt",
            "updatedAt", "updatedAt",
            "slug", "slug",
            "title", "title",
            "published", "published",
            "publishedOn", "publishedOn",
            "id", "id");

    private final ArticleRepository articles;
    private final AssetsService images;

    public ArticleStudioService(ArticleRepository articles, AssetsService images) {
        this.articles = articles;
        this.images = images;
    }

    @Transactional(readOnly = true)
    public PagedModel<ArticleResponse> list(String page, String size, String search, String sort) {
        var pageRequest = StudioSupport.pageRequest(page, size, sort, SORTS, "createdAt", true, "id");
        var searchValue = StudioSupport.search(search);
        var result = articles.findAll(searchSpec(searchValue), pageRequest);
        return new PagedModel<>(result.map(ArticleStudioService::response));
    }

    @Transactional(readOnly = true)
    public ArticleResponse get(UUID id) {
        return articles.findById(id)
                .map(ArticleStudioService::response)
                .orElseThrow(() -> StudioSupport.notFound("Article not found"));
    }

    @Transactional
    public ArticleResponse create(ArticleInput input) {
        var values = validated(input);
        var now = StudioSupport.now();
        var entity = new ArticleEntity(
                UUID.randomUUID(),
                values.slug(),
                values.title(),
                values.description(),
                values.imageId(),
                values.body(),
                values.published(),
                values.publishedOn(),
                now,
                now);
        return response(save(entity));
    }

    @Transactional
    public ArticleResponse update(UUID id, ArticleInput input, String expectedUpdatedAt) {
        var values = validated(input);
        var expected = StudioSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        var entity = articles.findLockedById(id)
                .orElseThrow(() -> StudioSupport.notFound("Article not found"));
        if (!StudioSupport.sameInstant(entity.getUpdatedAt(), expected)) {
            throw StudioSupport.conflict();
        }
        entity.update(
                values.slug(),
                values.title(),
                values.description(),
                values.imageId(),
                values.body(),
                values.published(),
                values.publishedOn(),
                StudioSupport.nextTimestamp(entity.getUpdatedAt()));
        return response(save(entity));
    }

    @Transactional
    public void delete(UUID id) {
        var entity = articles.findById(id)
                .orElseThrow(() -> StudioSupport.notFound("Article not found"));
        articles.delete(entity);
    }

    private ArticleEntity save(ArticleEntity entity) {
        try {
            return articles.saveAndFlush(entity);
        } catch (DataIntegrityViolationException exception) {
            StudioSupport.translateIntegrity(exception);
            return entity;
        }
    }

    private Validated validated(ArticleInput input) {
        var publishedOn = StudioSupport.parseOptionalDate(input.publishedOn(), "publishedOn");
        var published = Boolean.TRUE.equals(input.published());
        StudioSupport.requirePublication(published, publishedOn);
        var imageId = StudioSupport.parseOptionalUuid(input.imageId(), "imageId");
        if (imageId != null) {
            images.requireImage(imageId, SITE);
        }
        return new Validated(input.slug(), input.title(), input.description(), imageId,
                input.body(), published, publishedOn);
    }

    private static Specification<ArticleEntity> searchSpec(String search) {
        return (root, query, builder) -> search.isEmpty()
                ? builder.conjunction()
                : builder.like(
                        builder.lower(root.get("title")),
                        StudioSupport.likePattern(search).toLowerCase(Locale.ROOT),
                        '\\');
    }

    private static ArticleResponse response(ArticleEntity entity) {
        return new ArticleResponse(
                StudioSupport.uuid(entity.getId()),
                entity.getSlug(),
                entity.getTitle(),
                entity.getDescription(),
                StudioSupport.uuid(entity.getImageId()),
                entity.getBody(),
                entity.isPublished(),
                StudioSupport.date(entity.getPublishedOn()),
                StudioSupport.timestamp(entity.getCreatedAt()),
                StudioSupport.timestamp(entity.getUpdatedAt()));
    }

    private record Validated(
            String slug,
            String title,
            String description,
            UUID imageId,
            String body,
            boolean published,
            LocalDate publishedOn) {
    }
}
