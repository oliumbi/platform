package ch.oliumbi.platform.unclet.showcases;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.shared.studio.StudioSupport;
import ch.oliumbi.platform.unclet.showcases.ShowcaseImageStudioModels.ShowcaseImageInput;
import ch.oliumbi.platform.unclet.showcases.ShowcaseImageStudioModels.ShowcaseImageResponse;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ShowcaseImageStudioService {

    private static final String SITE = "unclet";
    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "createdAt",
            "updatedAt", "updatedAt",
            "description", "description",
            "showcaseId", "id.showcaseId",
            "imageId", "id.imageId");

    private final ShowcaseImageRepository showcaseImages;
    private final ShowcaseRepository showcases;
    private final AssetsService images;

    public ShowcaseImageStudioService(ShowcaseImageRepository showcaseImages,
                                      ShowcaseRepository showcases,
                                      AssetsService images) {
        this.showcaseImages = showcaseImages;
        this.showcases = showcases;
        this.images = images;
    }

    @Transactional(readOnly = true)
    public PagedModel<ShowcaseImageResponse> list(String showcaseId,
                                                  String page,
                                                  String size,
                                                  String search,
                                                  String sort) {
        var parent = StudioSupport.parseUuid(showcaseId, "showcaseId");
        var pageable = StudioSupport.pageRequest(page, size, sort, SORTS, "createdAt", true, "id.imageId");
        var term = StudioSupport.search(search);
        var result = term.isEmpty()
                ? showcaseImages.findByShowcaseId(parent, pageable)
                : showcaseImages.findAll(descriptionMatches(parent, StudioSupport.likePattern(term)), pageable);
        return new PagedModel<>(result.map(ShowcaseImageStudioService::response));
    }

    @Transactional(readOnly = true)
    public ShowcaseImageResponse get(UUID showcaseId, UUID imageId) {
        return response(find(showcaseId, imageId));
    }

    @Transactional
    public ShowcaseImageResponse create(ShowcaseImageInput input) {
        var showcaseId = StudioSupport.parseUuid(input.showcaseId(), "showcaseId");
        var imageId = StudioSupport.parseUuid(input.imageId(), "imageId");
        requireShowcase(showcaseId);
        images.requireImage(imageId, SITE);
        var now = StudioSupport.now();
        var entity = new ShowcaseImageEntity(
                new ShowcaseImageId(showcaseId, imageId), input.description(), now, now);
        try {
            showcaseImages.saveAndFlush(entity);
        } catch (DataIntegrityViolationException exception) {
            StudioSupport.translateIntegrity(exception);
        }
        return response(entity);
    }

    @Transactional
    public ShowcaseImageResponse update(UUID showcaseId,
                                        UUID imageId,
                                        ShowcaseImageInput input,
                                        String expectedUpdatedAt) {
        var inputShowcaseId = StudioSupport.parseUuid(input.showcaseId(), "showcaseId");
        var inputImageId = StudioSupport.parseUuid(input.imageId(), "imageId");
        if (!showcaseId.equals(inputShowcaseId) || !imageId.equals(inputImageId)) {
            throw StudioSupport.validation("Key does not match the identity columns of unclet.showcase_image");
        }
        images.requireImage(imageId, SITE);
        var expected = StudioSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        var key = new ShowcaseImageId(showcaseId, imageId);
        var entity = showcaseImages.findForUpdate(key)
                .orElseThrow(() -> StudioSupport.notFound("Showcase image not found"));
        if (!StudioSupport.sameInstant(entity.getUpdatedAt(), expected)) {
            throw StudioSupport.conflict();
        }
        entity.updateDescription(input.description(), StudioSupport.nextTimestamp(entity.getUpdatedAt()));
        try {
            showcaseImages.flush();
        } catch (DataIntegrityViolationException exception) {
            StudioSupport.translateIntegrity(exception);
        }
        return response(entity);
    }

    @Transactional
    public void delete(UUID showcaseId, UUID imageId) {
        var entity = showcaseImages.findById(new ShowcaseImageId(showcaseId, imageId))
                .orElseThrow(() -> StudioSupport.notFound("Showcase image not found"));
        try {
            showcaseImages.delete(entity);
            showcaseImages.flush();
        } catch (DataIntegrityViolationException exception) {
            StudioSupport.translateIntegrity(exception);
        }
    }

    private void requireShowcase(UUID showcaseId) {
        if (!showcases.existsById(showcaseId)) {
            throw StudioSupport.notFound("Showcase not found");
        }
    }

    private ShowcaseImageEntity find(UUID showcaseId, UUID imageId) {
        return showcaseImages.findById(new ShowcaseImageId(showcaseId, imageId))
                .orElseThrow(() -> StudioSupport.notFound("Showcase image not found"));
    }

    private static Specification<ShowcaseImageEntity> descriptionMatches(UUID showcaseId, String pattern) {
        var lowerPattern = pattern.toLowerCase(Locale.ROOT);
        return (root, query, builder) -> builder.and(
                builder.equal(root.get("id").get("showcaseId"), showcaseId),
                builder.like(builder.lower(root.<String>get("description")), lowerPattern, '\\'));
    }

    private static ShowcaseImageResponse response(ShowcaseImageEntity entity) {
        return new ShowcaseImageResponse(
                entity.getId().getShowcaseId().toString(),
                entity.getId().getImageId().toString(),
                entity.getDescription(),
                StudioSupport.timestamp(entity.getCreatedAt()),
                StudioSupport.timestamp(entity.getUpdatedAt()));
    }
}
