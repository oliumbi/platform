package ch.oliumbi.platform.jublawoma.stories;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.jublawoma.stories.StoryModels.StoryInput;
import ch.oliumbi.platform.jublawoma.stories.StoryModels.StoryResponse;
import ch.oliumbi.platform.shared.studio.StudioSupport;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StoryStudioService {

    private static final String SITE = "jublawoma";
    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "createdAt",
            "updatedAt", "updatedAt",
            "title", "title",
            "slug", "slug",
            "author", "author",
            "publishedOn", "publishedOn",
            "id", "id");

    private final StoryRepository stories;
    private final AssetsService images;

    public StoryStudioService(StoryRepository stories, AssetsService images) {
        this.stories = stories;
        this.images = images;
    }

    @Transactional(readOnly = true)
    public PagedModel<StoryResponse> list(String page, String size, String search, String sort) {
        var term = StudioSupport.search(search);
        var pageable = StudioSupport.pageRequest(page, size, sort, SORTS, "createdAt", true, "id");
        var result = term.isEmpty()
                ? stories.findAll(pageable)
                : stories.searchByTitle(StudioSupport.likePattern(term), pageable);
        return new PagedModel<>(result.map(StoryStudioService::toResponse));
    }

    @Transactional(readOnly = true)
    public StoryResponse get(UUID id) {
        return toResponse(find(id));
    }

    @Transactional
    public StoryResponse create(StoryInput input) {
        var values = validated(input);
        var now = StudioSupport.now();
        var entity = new StoryEntity(
                UUID.randomUUID(),
                values.slug(),
                values.title(),
                values.description(),
                values.author(),
                values.imageId(),
                values.body(),
                values.published(),
                values.publishedOn(),
                now,
                now);
        persist(entity);
        return toResponse(entity);
    }

    @Transactional
    public StoryResponse update(UUID id, StoryInput input, String expectedUpdatedAt) {
        var values = validated(input);
        var expected = StudioSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        var entity = stories.findLockedById(id).orElseThrow(() -> StudioSupport.notFound("Story not found"));
        if (!StudioSupport.sameInstant(entity.getUpdatedAt(), expected)) {
            throw StudioSupport.conflict();
        }
        entity.update(
                values.slug(),
                values.title(),
                values.description(),
                values.author(),
                values.imageId(),
                values.body(),
                values.published(),
                values.publishedOn(),
                StudioSupport.nextTimestamp(entity.getUpdatedAt()));
        persist(entity);
        return toResponse(entity);
    }

    @Transactional
    public void delete(UUID id) {
        var entity = find(id);
        stories.delete(entity);
        stories.flush();
    }

    static Validated validate(StoryInput input) {
        var publishedOn = StudioSupport.parseOptionalDate(input.publishedOn(), "publishedOn");
        var published = Boolean.TRUE.equals(input.published());
        StudioSupport.requirePublication(published, publishedOn);
        var imageId = StudioSupport.parseOptionalUuid(input.imageId(), "imageId");
        return new Validated(
                input.slug(),
                input.title(),
                input.description(),
                input.author(),
                imageId,
                input.body(),
                published,
                publishedOn);
    }

    static StoryResponse toResponse(StoryEntity entity) {
        return new StoryResponse(
                entity.getId().toString(),
                entity.getSlug(),
                entity.getTitle(),
                entity.getDescription(),
                entity.getAuthor(),
                StudioSupport.uuid(entity.getImageId()),
                entity.getBody(),
                entity.isPublished(),
                StudioSupport.date(entity.getPublishedOn()),
                StudioSupport.timestamp(entity.getCreatedAt()),
                StudioSupport.timestamp(entity.getUpdatedAt()));
    }

    private Validated validated(StoryInput input) {
        var values = validate(input);
        if (values.imageId() != null) {
            images.requireImage(values.imageId(), SITE);
        }
        return values;
    }

    private StoryEntity find(UUID id) {
        return stories.findById(id).orElseThrow(() -> StudioSupport.notFound("Story not found"));
    }

    private void persist(StoryEntity entity) {
        try {
            stories.saveAndFlush(entity);
        } catch (DataIntegrityViolationException exception) {
            StudioSupport.translateIntegrity(exception);
        }
    }

    record Validated(
            String slug,
            String title,
            String description,
            String author,
            UUID imageId,
            String body,
            boolean published,
            LocalDate publishedOn) {}
}
