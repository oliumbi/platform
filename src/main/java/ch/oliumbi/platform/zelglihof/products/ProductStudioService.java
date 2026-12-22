package ch.oliumbi.platform.zelglihof.products;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.shared.studio.StudioSupport;
import ch.oliumbi.platform.zelglihof.products.ProductStudioModels.ProductInput;
import ch.oliumbi.platform.zelglihof.products.ProductStudioModels.ProductResponse;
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
public class ProductStudioService {

    private static final String SITE = "zelglihof";
    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "createdAt",
            "updatedAt", "updatedAt",
            "name", "name",
            "visible", "visible",
            "reservable", "reservable",
            "startsAt", "startsAt",
            "endsAt", "endsAt",
            "archivedAt", "archivedAt",
            "id", "id");

    private final ProductRepository products;
    private final AssetsService images;

    public ProductStudioService(ProductRepository products, AssetsService images) {
        this.products = products;
        this.images = images;
    }

    @Transactional(readOnly = true)
    public PagedModel<ProductResponse> list(String page, String size, String search, String sort) {
        var pageRequest = StudioSupport.pageRequest(page, size, sort, SORTS, "createdAt", true, "id");
        var searchValue = StudioSupport.search(search);
        var result = products.findAll(searchSpec(searchValue), pageRequest);
        return new PagedModel<>(result.map(ProductStudioService::response));
    }

    @Transactional(readOnly = true)
    public ProductResponse get(UUID id) {
        return products.findById(id)
                .map(ProductStudioService::response)
                .orElseThrow(() -> StudioSupport.notFound("Product not found"));
    }

    @Transactional
    public ProductResponse create(ProductInput input) {
        var values = validated(input);
        var now = StudioSupport.now();
        var entity = new ProductEntity(
                UUID.randomUUID(),
                values.name(),
                values.description(),
                values.body(),
                values.imageId(),
                values.visible(),
                values.reservable(),
                values.startsAt(),
                values.endsAt(),
                now,
                now);
        return response(save(entity));
    }

    @Transactional
    public ProductResponse update(UUID id, ProductInput input, String expectedUpdatedAt) {
        var values = validated(input);
        var expected = StudioSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        var entity = products.findLockedById(id).orElseThrow(() -> StudioSupport.notFound("Product not found"));
        if (!StudioSupport.sameInstant(entity.getUpdatedAt(), expected)) {
            throw StudioSupport.conflict();
        }
        entity.update(
                values.name(),
                values.description(),
                values.body(),
                values.imageId(),
                values.visible(),
                values.reservable(),
                values.startsAt(),
                values.endsAt(),
                StudioSupport.nextTimestamp(entity.getUpdatedAt()));
        return response(save(entity));
    }

    @Transactional
    public ProductResponse archive(UUID id, String expectedUpdatedAt, String actor) {
        var expected = StudioSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        var entity = products.findLockedById(id).orElseThrow(() -> StudioSupport.notFound("Product not found"));
        if (!StudioSupport.sameInstant(entity.getUpdatedAt(), expected)) {
            throw StudioSupport.conflict();
        }
        if (entity.getArchivedAt() != null) {
            throw StudioSupport.forbidden("Record not found or no longer editable");
        }
        entity.archive(actor, StudioSupport.nextTimestamp(entity.getUpdatedAt()));
        return response(save(entity));
    }

    @Transactional
    public void delete(UUID id) {
        // Product deletion would cascade through variants and orphan reservation
        // history; the Studio retires products by archiving them instead.
        throw StudioSupport.forbidden(
                "Products cannot be deleted while reservation lifecycle is unresolved; make the product unavailable instead");
    }

    private ProductEntity save(ProductEntity entity) {
        try {
            return products.saveAndFlush(entity);
        } catch (DataIntegrityViolationException exception) {
            StudioSupport.translateIntegrity(exception);
            return entity;
        }
    }

    private Validated validated(ProductInput input) {
        var startsAt = StudioSupport.parseOptionalTimestamp(input.startsAt(), "startsAt");
        var endsAt = StudioSupport.parseOptionalTimestamp(input.endsAt(), "endsAt");
        StudioSupport.requireOptionalTimestampRange(startsAt, endsAt);
        var imageId = StudioSupport.parseOptionalUuid(input.imageId(), "imageId");
        if (imageId != null) {
            images.requireImage(imageId, SITE);
        }
        return new Validated(
                input.name(),
                input.description(),
                input.body(),
                imageId,
                Boolean.TRUE.equals(input.visible()),
                Boolean.TRUE.equals(input.reservable()),
                startsAt,
                endsAt);
    }

    private static Specification<ProductEntity> searchSpec(String search) {
        return (root, query, builder) -> search.isEmpty()
                ? builder.conjunction()
                : builder.like(
                        builder.lower(root.get("name")),
                        StudioSupport.likePattern(search).toLowerCase(Locale.ROOT),
                        '\\');
    }

    private static ProductResponse response(ProductEntity entity) {
        return new ProductResponse(
                StudioSupport.uuid(entity.getId()),
                entity.getName(),
                entity.getDescription(),
                entity.getBody(),
                StudioSupport.uuid(entity.getImageId()),
                entity.isVisible(),
                entity.isReservable(),
                StudioSupport.timestamp(entity.getStartsAt()),
                StudioSupport.timestamp(entity.getEndsAt()),
                StudioSupport.timestamp(entity.getArchivedAt()),
                entity.getArchivedBy(),
                StudioSupport.timestamp(entity.getCreatedAt()),
                StudioSupport.timestamp(entity.getUpdatedAt()));
    }

    private record Validated(
            String name,
            String description,
            String body,
            UUID imageId,
            boolean visible,
            boolean reservable,
            OffsetDateTime startsAt,
            OffsetDateTime endsAt) {}
}
