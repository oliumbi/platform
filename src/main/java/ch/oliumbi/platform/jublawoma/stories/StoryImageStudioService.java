package ch.oliumbi.platform.jublawoma.stories;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.jublawoma.stories.StoryImageModels.StoryImageInput;
import ch.oliumbi.platform.jublawoma.stories.StoryImageModels.StoryImageResponse;
import ch.oliumbi.platform.shared.studio.StudioSupport;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StoryImageStudioService {

    private static final String SITE = "jublawoma";
    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "createdAt",
            "updatedAt", "updatedAt",
            "description", "description",
            "storyId", "id.storyId",
            "imageId", "id.imageId");

    private final StoryImageRepository storyImages;
    private final StoryRepository stories;
    private final AssetsService images;

    public StoryImageStudioService(StoryImageRepository storyImages,
                                   StoryRepository stories,
                                   AssetsService images) {
        this.storyImages = storyImages;
        this.stories = stories;
        this.images = images;
    }

    @Transactional(readOnly = true)
    public PagedModel<StoryImageResponse> list(String storyId,
                                               String page,
                                               String size,
                                               String search,
                                               String sort) {
        var parent = StudioSupport.parseUuid(storyId, "storyId");
        var term = StudioSupport.search(search);
        var pageable = StudioSupport.pageRequest(page, size, sort, SORTS, "createdAt", true, "id.imageId");
        var result = term.isEmpty()
                ? storyImages.findByIdStoryId(parent, pageable)
                : storyImages.searchByStoryId(parent, StudioSupport.likePattern(term), pageable);
        return new PagedModel<>(result.map(StoryImageStudioService::toResponse));
    }

    @Transactional(readOnly = true)
    public StoryImageResponse get(UUID storyId, UUID imageId) {
        return toResponse(find(storyId, imageId));
    }

    @Transactional
    public StoryImageResponse create(StoryImageInput input) {
        var key = parseKey(input);
        if (!stories.existsById(key.getStoryId())) {
            throw StudioSupport.notFound("Story not found");
        }
        images.requireImage(key.getImageId(), SITE);
        var now = StudioSupport.now();
        var entity = new StoryImageEntity(key, input.description(), now, now);
        persist(entity);
        return toResponse(entity);
    }

    @Transactional
    public StoryImageResponse update(UUID storyId,
                                     UUID imageId,
                                     StoryImageInput input,
                                     String expectedUpdatedAt) {
        var key = parseKey(input);
        if (!storyId.equals(key.getStoryId()) || !imageId.equals(key.getImageId())) {
            throw StudioSupport.validation("Key does not match the identity columns of jublawoma.story_image");
        }
        images.requireImage(imageId, SITE);
        var expected = StudioSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        var entity = storyImages.findLockedById(new StoryImageId(storyId, imageId))
                .orElseThrow(() -> StudioSupport.notFound("Story image not found"));
        if (!StudioSupport.sameInstant(entity.getUpdatedAt(), expected)) {
            throw StudioSupport.conflict();
        }
        entity.updateDescription(input.description(), StudioSupport.nextTimestamp(entity.getUpdatedAt()));
        persist(entity);
        return toResponse(entity);
    }

    @Transactional
    public void delete(UUID storyId, UUID imageId) {
        var entity = find(storyId, imageId);
        storyImages.delete(entity);
        storyImages.flush();
    }

    static StoryImageId parseKey(StoryImageInput input) {
        return new StoryImageId(
                StudioSupport.parseUuid(input.storyId(), "storyId"),
                StudioSupport.parseUuid(input.imageId(), "imageId"));
    }

    static StoryImageResponse toResponse(StoryImageEntity entity) {
        return new StoryImageResponse(
                entity.getId().getStoryId().toString(),
                entity.getId().getImageId().toString(),
                entity.getDescription(),
                StudioSupport.timestamp(entity.getCreatedAt()),
                StudioSupport.timestamp(entity.getUpdatedAt()));
    }

    private StoryImageEntity find(UUID storyId, UUID imageId) {
        return storyImages.findById(new StoryImageId(storyId, imageId))
                .orElseThrow(() -> StudioSupport.notFound("Story image not found"));
    }

    private void persist(StoryImageEntity entity) {
        try {
            storyImages.saveAndFlush(entity);
        } catch (DataIntegrityViolationException exception) {
            StudioSupport.translateIntegrity(exception);
        }
    }
}
