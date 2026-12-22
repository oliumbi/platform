package ch.oliumbi.platform.unclet.showcases;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.shared.studio.StudioSupport;
import ch.oliumbi.platform.unclet.showcases.ShowcaseStudioModels.ShowcaseInput;
import ch.oliumbi.platform.unclet.showcases.ShowcaseStudioModels.ShowcaseResponse;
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
public class ShowcaseStudioService {

    private static final String SITE = "unclet";
    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "createdAt",
            "updatedAt", "updatedAt",
            "title", "title",
            "slug", "slug",
            "location", "location",
            "publishedOn", "publishedOn",
            "id", "id");

    private final ShowcaseRepository showcases;
    private final AssetsService images;

    public ShowcaseStudioService(ShowcaseRepository showcases, AssetsService images) {
        this.showcases = showcases;
        this.images = images;
    }

    @Transactional(readOnly = true)
    public PagedModel<ShowcaseResponse> list(String page, String size, String search, String sort) {
        var pageable = StudioSupport.pageRequest(page, size, sort, SORTS, "createdAt", true, "id");
        var term = StudioSupport.search(search);
        var result = term.isEmpty()
                ? showcases.findAll(pageable)
                : showcases.findAll(titleMatches(StudioSupport.likePattern(term)), pageable);
        return new PagedModel<>(result.map(ShowcaseStudioService::response));
    }

    @Transactional(readOnly = true)
    public ShowcaseResponse get(UUID id) {
        return response(find(id));
    }

    @Transactional
    public ShowcaseResponse create(ShowcaseInput input) {
        var values = validated(input);
        var now = StudioSupport.now();
        var entity = new ShowcaseEntity(
                UUID.randomUUID(),
                values.slug(),
                values.title(),
                values.location(),
                values.guestCount(),
                values.imageId(),
                values.published(),
                values.publishedOn(),
                values.body(),
                now,
                now);
        try {
            showcases.saveAndFlush(entity);
        } catch (DataIntegrityViolationException exception) {
            StudioSupport.translateIntegrity(exception);
        }
        return response(entity);
    }

    @Transactional
    public ShowcaseResponse update(UUID id, ShowcaseInput input, String expectedUpdatedAt) {
        var values = validated(input);
        var expected = StudioSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        var entity = showcases.findForUpdate(id).orElseThrow(() -> StudioSupport.notFound("Showcase not found"));
        if (!StudioSupport.sameInstant(entity.getUpdatedAt(), expected)) {
            throw StudioSupport.conflict();
        }
        entity.update(
                values.slug(),
                values.title(),
                values.location(),
                values.guestCount(),
                values.imageId(),
                values.published(),
                values.publishedOn(),
                values.body(),
                StudioSupport.nextTimestamp(entity.getUpdatedAt()));
        try {
            showcases.flush();
        } catch (DataIntegrityViolationException exception) {
            StudioSupport.translateIntegrity(exception);
        }
        return response(entity);
    }

    @Transactional
    public void delete(UUID id) {
        var entity = showcases.findById(id).orElseThrow(() -> StudioSupport.notFound("Showcase not found"));
        try {
            showcases.delete(entity);
            showcases.flush();
        } catch (DataIntegrityViolationException exception) {
            StudioSupport.translateIntegrity(exception);
        }
    }

    private Validated validated(ShowcaseInput input) {
        var publishedOn = StudioSupport.parseOptionalDate(input.publishedOn(), "publishedOn");
        var published = Boolean.TRUE.equals(input.published());
        StudioSupport.requirePublication(published, publishedOn);
        var imageId = StudioSupport.parseOptionalUuid(input.imageId(), "imageId");
        if (imageId != null) {
            images.requireImage(imageId, SITE);
        }
        return new Validated(
                input.slug(),
                input.title(),
                input.location(),
                input.guestCount(),
                imageId,
                published,
                publishedOn,
                input.body());
    }

    private ShowcaseEntity find(UUID id) {
        return showcases.findById(id).orElseThrow(() -> StudioSupport.notFound("Showcase not found"));
    }

    private static Specification<ShowcaseEntity> titleMatches(String pattern) {
        var lowerPattern = pattern.toLowerCase(Locale.ROOT);
        return (root, query, builder) -> builder.like(builder.lower(root.<String>get("title")), lowerPattern, '\\');
    }

    private static ShowcaseResponse response(ShowcaseEntity entity) {
        return new ShowcaseResponse(
                entity.getId().toString(),
                entity.getSlug(),
                entity.getTitle(),
                entity.getLocation(),
                entity.getGuestCount(),
                StudioSupport.uuid(entity.getImageId()),
                entity.isPublished(),
                StudioSupport.date(entity.getPublishedOn()),
                entity.getBody(),
                StudioSupport.timestamp(entity.getCreatedAt()),
                StudioSupport.timestamp(entity.getUpdatedAt()));
    }

    private record Validated(
            String slug,
            String title,
            String location,
            int guestCount,
            UUID imageId,
            boolean published,
            LocalDate publishedOn,
            String body) {}
}
