package ch.oliumbi.platform.jublawoma.promotions;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.jublawoma.promotions.PromotionModels.PromotionInput;
import ch.oliumbi.platform.jublawoma.promotions.PromotionModels.PromotionResponse;
import ch.oliumbi.platform.shared.studio.StudioSupport;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PromotionStudioService {

    private static final String SITE = "jublawoma";
    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "createdAt",
            "updatedAt", "updatedAt",
            "title", "title",
            "startsAt", "startsAt",
            "endsAt", "endsAt",
            "id", "id");

    private final PromotionRepository promotions;
    private final AssetsService images;

    public PromotionStudioService(PromotionRepository promotions, AssetsService images) {
        this.promotions = promotions;
        this.images = images;
    }

    @Transactional(readOnly = true)
    public PagedModel<PromotionResponse> list(String page, String size, String search, String sort) {
        var term = StudioSupport.search(search);
        var pageable = StudioSupport.pageRequest(page, size, sort, SORTS, "createdAt", true, "id");
        var result = term.isEmpty()
                ? promotions.findAll(pageable)
                : promotions.searchByTitle(StudioSupport.likePattern(term), pageable);
        return new PagedModel<>(result.map(PromotionStudioService::toResponse));
    }

    @Transactional(readOnly = true)
    public PromotionResponse get(UUID id) {
        return toResponse(find(id));
    }

    @Transactional
    public PromotionResponse create(PromotionInput input) {
        var values = validated(input);
        var now = StudioSupport.now();
        var entity = new PromotionEntity(
                UUID.randomUUID(),
                values.title(),
                values.description(),
                values.link(),
                values.imageId(),
                values.startsAt(),
                values.endsAt(),
                now,
                now);
        persist(entity);
        return toResponse(entity);
    }

    @Transactional
    public PromotionResponse update(UUID id, PromotionInput input, String expectedUpdatedAt) {
        var values = validated(input);
        var expected = StudioSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        var entity = promotions.findLockedById(id).orElseThrow(() -> StudioSupport.notFound("Promotion not found"));
        if (!StudioSupport.sameInstant(entity.getUpdatedAt(), expected)) {
            throw StudioSupport.conflict();
        }
        entity.update(
                values.title(),
                values.description(),
                values.link(),
                values.imageId(),
                values.startsAt(),
                values.endsAt(),
                StudioSupport.nextTimestamp(entity.getUpdatedAt()));
        persist(entity);
        return toResponse(entity);
    }

    @Transactional
    public void delete(UUID id) {
        var entity = find(id);
        promotions.delete(entity);
        promotions.flush();
    }

    static Validated validate(PromotionInput input) {
        StudioSupport.requireValidLink(input.link());
        var startsAt = StudioSupport.parseTimestamp(input.startsAt(), "startsAt");
        var endsAt = StudioSupport.parseTimestamp(input.endsAt(), "endsAt");
        StudioSupport.requireTimestampRange(startsAt, endsAt);
        var imageId = StudioSupport.parseOptionalUuid(input.imageId(), "imageId");
        return new Validated(input.title(), input.description(), input.link(), imageId, startsAt, endsAt);
    }

    static PromotionResponse toResponse(PromotionEntity entity) {
        return new PromotionResponse(
                entity.getId().toString(),
                entity.getTitle(),
                entity.getDescription(),
                entity.getLink(),
                StudioSupport.uuid(entity.getImageId()),
                StudioSupport.timestamp(entity.getStartsAt()),
                StudioSupport.timestamp(entity.getEndsAt()),
                StudioSupport.timestamp(entity.getCreatedAt()),
                StudioSupport.timestamp(entity.getUpdatedAt()));
    }

    private Validated validated(PromotionInput input) {
        var values = validate(input);
        if (values.imageId() != null) {
            images.requireImage(values.imageId(), SITE);
        }
        return values;
    }

    private PromotionEntity find(UUID id) {
        return promotions.findById(id).orElseThrow(() -> StudioSupport.notFound("Promotion not found"));
    }

    private void persist(PromotionEntity entity) {
        try {
            promotions.saveAndFlush(entity);
        } catch (DataIntegrityViolationException exception) {
            StudioSupport.translateIntegrity(exception);
        }
    }

    record Validated(
            String title,
            String description,
            String link,
            UUID imageId,
            OffsetDateTime startsAt,
            OffsetDateTime endsAt) {}
}
