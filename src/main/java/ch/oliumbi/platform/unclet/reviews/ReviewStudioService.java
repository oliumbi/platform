package ch.oliumbi.platform.unclet.reviews;

import ch.oliumbi.platform.shared.studio.StudioSupport;
import ch.oliumbi.platform.unclet.reviews.ReviewStudioModels.ReviewInput;
import ch.oliumbi.platform.unclet.reviews.ReviewStudioModels.ReviewResponse;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewStudioService {

    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "createdAt",
            "updatedAt", "updatedAt",
            "name", "name",
            "stars", "stars",
            "visible", "visible",
            "id", "id");

    private final ReviewRepository reviews;

    public ReviewStudioService(ReviewRepository reviews) {
        this.reviews = reviews;
    }

    @Transactional(readOnly = true)
    public PagedModel<ReviewResponse> list(String page, String size, String search, String sort) {
        var pageable = StudioSupport.pageRequest(page, size, sort, SORTS, "createdAt", true, "id");
        var term = StudioSupport.search(search);
        var result = term.isEmpty()
                ? reviews.findAll(pageable)
                : reviews.findAll(nameMatches(StudioSupport.likePattern(term)), pageable);
        return new PagedModel<>(result.map(ReviewStudioService::response));
    }

    @Transactional(readOnly = true)
    public ReviewResponse get(UUID id) {
        return response(find(id));
    }

    @Transactional
    public ReviewResponse create(ReviewInput input) {
        var now = StudioSupport.now();
        var entity = new ReviewEntity(
                UUID.randomUUID(),
                input.stars(),
                input.name(),
                input.description(),
                Boolean.TRUE.equals(input.visible()),
                null,
                now,
                now);
        try {
            reviews.saveAndFlush(entity);
        } catch (DataIntegrityViolationException exception) {
            StudioSupport.translateIntegrity(exception);
        }
        return response(entity);
    }

    @Transactional
    public ReviewResponse update(UUID id, ReviewInput input, String expectedUpdatedAt) {
        var expected = StudioSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        var entity = reviews.findForUpdate(id).orElseThrow(() -> StudioSupport.notFound("Review not found"));
        if (!StudioSupport.sameInstant(entity.getUpdatedAt(), expected)) {
            throw StudioSupport.conflict();
        }
        entity.update(
                input.stars(),
                input.name(),
                input.description(),
                Boolean.TRUE.equals(input.visible()),
                StudioSupport.nextTimestamp(entity.getUpdatedAt()));
        try {
            reviews.flush();
        } catch (DataIntegrityViolationException exception) {
            StudioSupport.translateIntegrity(exception);
        }
        return response(entity);
    }

    @Transactional
    public void delete(UUID id) {
        var entity = reviews.findById(id).orElseThrow(() -> StudioSupport.notFound("Review not found"));
        try {
            reviews.delete(entity);
            reviews.flush();
        } catch (DataIntegrityViolationException exception) {
            StudioSupport.translateIntegrity(exception);
        }
    }

    private ReviewEntity find(UUID id) {
        return reviews.findById(id).orElseThrow(() -> StudioSupport.notFound("Review not found"));
    }

    private static Specification<ReviewEntity> nameMatches(String pattern) {
        var lowerPattern = pattern.toLowerCase(Locale.ROOT);
        return (root, query, builder) -> builder.like(builder.lower(root.<String>get("name")), lowerPattern, '\\');
    }

    private static ReviewResponse response(ReviewEntity entity) {
        return new ReviewResponse(
                entity.getId().toString(),
                entity.getStars(),
                entity.getName(),
                entity.getDescription(),
                entity.isVisible(),
                StudioSupport.timestamp(entity.getCreatedAt()),
                StudioSupport.timestamp(entity.getUpdatedAt()));
    }
}
