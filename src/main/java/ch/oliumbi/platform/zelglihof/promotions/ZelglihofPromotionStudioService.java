package ch.oliumbi.platform.zelglihof.promotions;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.shared.studio.StudioSupport;
import ch.oliumbi.platform.zelglihof.promotions.PromotionStudioModels.PromotionInput;
import ch.oliumbi.platform.zelglihof.promotions.PromotionStudioModels.PromotionResponse;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ZelglihofPromotionStudioService {

    private static final String SITE = "zelglihof";
    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "createdAt",
            "updatedAt", "updatedAt",
            "title", "title",
            "startsAt", "startsAt",
            "endsAt", "endsAt",
            "id", "id");

    private final ZelglihofPromotionRepository promotions;
    private final AssetsService images;

    public ZelglihofPromotionStudioService(ZelglihofPromotionRepository promotions, AssetsService images) {
        this.promotions = promotions;
        this.images = images;
    }

    @Transactional(readOnly = true)
    public PagedModel<PromotionResponse> list(String page, String size, String search, String sort) {
        var pageRequest = StudioSupport.pageRequest(page, size, sort, SORTS, "createdAt", true, "id");
        var searchValue = StudioSupport.search(search);
        var result = promotions.findAll(searchSpec(searchValue), pageRequest);
        return new PagedModel<>(result.map(ZelglihofPromotionStudioService::response));
    }

    @Transactional(readOnly = true)
    public PromotionResponse get(UUID id) {
        return promotions.findById(id)
                .map(ZelglihofPromotionStudioService::response)
                .orElseThrow(() -> StudioSupport.notFound("Promotion not found"));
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
        return response(save(entity));
    }

    @Transactional
    public PromotionResponse update(UUID id, PromotionInput input, String expectedUpdatedAt) {
        var values = validated(input);
        var expected = StudioSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        var entity = promotions.findLockedById(id)
                .orElseThrow(() -> StudioSupport.notFound("Promotion not found"));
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
        return response(save(entity));
    }

    @Transactional
    public void delete(UUID id) {
        var entity = promotions.findById(id)
                .orElseThrow(() -> StudioSupport.notFound("Promotion not found"));
        promotions.delete(entity);
    }

    private PromotionEntity save(PromotionEntity entity) {
        try {
            return promotions.saveAndFlush(entity);
        } catch (DataIntegrityViolationException exception) {
            StudioSupport.translateIntegrity(exception);
            return entity;
        }
    }

    private Validated validated(PromotionInput input) {
        StudioSupport.requireValidLink(input.link());
        var startsAt = StudioSupport.parseTimestamp(input.startsAt(), "startsAt");
        var endsAt = StudioSupport.parseTimestamp(input.endsAt(), "endsAt");
        StudioSupport.requireTimestampRange(startsAt, endsAt);
        var imageId = StudioSupport.parseOptionalUuid(input.imageId(), "imageId");
        if (imageId != null) {
            images.requireImage(imageId, SITE);
        }
        return new Validated(input.title(), input.description(), input.link(), imageId, startsAt, endsAt);
    }

    private static Specification<PromotionEntity> searchSpec(String search) {
        return (root, query, builder) -> search.isEmpty()
                ? builder.conjunction()
                : builder.like(
                        builder.lower(root.get("title")),
                        StudioSupport.likePattern(search).toLowerCase(Locale.ROOT),
                        '\\');
    }

    private static PromotionResponse response(PromotionEntity entity) {
        return new PromotionResponse(
                StudioSupport.uuid(entity.getId()),
                entity.getTitle(),
                entity.getDescription(),
                entity.getLink(),
                StudioSupport.uuid(entity.getImageId()),
                StudioSupport.timestamp(entity.getStartsAt()),
                StudioSupport.timestamp(entity.getEndsAt()),
                StudioSupport.timestamp(entity.getCreatedAt()),
                StudioSupport.timestamp(entity.getUpdatedAt()));
    }

    private record Validated(
            String title,
            String description,
            String link,
            UUID imageId,
            OffsetDateTime startsAt,
            OffsetDateTime endsAt) {
    }
}
