package ch.oliumbi.platform.zelglihof.products;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.shared.studio.StudioSupport;
import ch.oliumbi.platform.zelglihof.products.ProductVariantStudioModels.ProductVariantInput;
import ch.oliumbi.platform.zelglihof.products.ProductVariantStudioModels.ProductVariantResponse;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductVariantStudioService {

    private static final String SITE = "zelglihof";
    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "createdAt",
            "updatedAt", "updatedAt",
            "name", "name",
            "productId", "product.id",
            "price", "price",
            "quantity", "quantity",
            "archivedAt", "archivedAt",
            "id", "id");

    private final ProductVariantRepository variants;
    private final ProductRepository products;
    private final AssetsService images;

    public ProductVariantStudioService(ProductVariantRepository variants,
                                       ProductRepository products,
                                       AssetsService images) {
        this.variants = variants;
        this.products = products;
        this.images = images;
    }

    @Transactional(readOnly = true)
    public PagedModel<ProductVariantResponse> list(String productId,
                                                   String page,
                                                   String size,
                                                   String search,
                                                   String sort) {
        var parent = StudioSupport.parseUuid(productId, "productId");
        var pageRequest = StudioSupport.pageRequest(page, size, sort, SORTS, "createdAt", true, "id");
        var searchValue = StudioSupport.search(search);
        var result = variants.findAll(scopeSpec(parent, searchValue), pageRequest);
        return new PagedModel<>(result.map(ProductVariantStudioService::response));
    }

    @Transactional(readOnly = true)
    public ProductVariantResponse get(UUID id) {
        return variants.findById(id)
                .map(ProductVariantStudioService::response)
                .orElseThrow(() -> StudioSupport.notFound("Product variant not found"));
    }

    @Transactional
    public ProductVariantResponse create(ProductVariantInput input) {
        var values = validated(input);
        var product = products.findById(values.productId())
                .orElseThrow(() -> StudioSupport.notFound("Product not found"));
        var now = StudioSupport.now();
        var entity = new ProductVariantEntity(
                UUID.randomUUID(),
                product,
                values.name(),
                values.description(),
                values.imageId(),
                values.price(),
                values.quantity(),
                now,
                now);
        return response(save(entity));
    }

    @Transactional
    public ProductVariantResponse update(UUID id, ProductVariantInput input, String expectedUpdatedAt) {
        var values = validated(input);
        var entity = variants.findLockedById(id)
                .orElseThrow(() -> StudioSupport.notFound("Product variant not found"));
        if (!entity.getProduct().getId().equals(values.productId())) {
            throw StudioSupport.validation(
                    "Key does not match the identity columns of zelglihof.product_variant");
        }
        var expected = StudioSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        if (!StudioSupport.sameInstant(entity.getUpdatedAt(), expected)) {
            throw StudioSupport.conflict();
        }
        entity.update(
                values.name(),
                values.description(),
                values.imageId(),
                values.price(),
                values.quantity(),
                StudioSupport.nextTimestamp(entity.getUpdatedAt()));
        return response(save(entity));
    }

    @Transactional
    public ProductVariantResponse archive(UUID id, String expectedUpdatedAt, String actor) {
        var expected = StudioSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        var entity = variants.findLockedById(id)
                .orElseThrow(() -> StudioSupport.notFound("Product variant not found"));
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
        // Reservations keep snapshots, but deleting a variant also destroys the
        // stock row a future cancellation policy needs to restore.
        throw StudioSupport.forbidden(
                "Product variants cannot be deleted while reservation history depends on them");
    }

    private ProductVariantEntity save(ProductVariantEntity entity) {
        try {
            return variants.saveAndFlush(entity);
        } catch (DataIntegrityViolationException exception) {
            StudioSupport.translateIntegrity(exception);
            return entity;
        }
    }

    private Validated validated(ProductVariantInput input) {
        var productId = StudioSupport.parseUuid(input.productId(), "productId");
        var imageId = StudioSupport.parseOptionalUuid(input.imageId(), "imageId");
        if (imageId != null) {
            images.requireImage(imageId, SITE);
        }
        if (input.quantity() != null && input.quantity() < 0) {
            throw StudioSupport.validation("quantity must not be negative");
        }
        return new Validated(productId, input.name(), input.description(), imageId,
                input.price(), input.quantity());
    }

    private static Specification<ProductVariantEntity> scopeSpec(UUID productId, String search) {
        return (root, query, builder) -> {
            var scoped = builder.equal(root.get("product").get("id"), productId);
            if (search.isEmpty()) {
                return scoped;
            }
            var matches = builder.like(
                    builder.lower(root.get("name")),
                    StudioSupport.likePattern(search).toLowerCase(Locale.ROOT),
                    '\\');
            return builder.and(scoped, matches);
        };
    }

    private static ProductVariantResponse response(ProductVariantEntity entity) {
        return new ProductVariantResponse(
                StudioSupport.uuid(entity.getId()),
                StudioSupport.uuid(entity.getProduct().getId()),
                entity.getName(),
                entity.getDescription(),
                StudioSupport.uuid(entity.getImageId()),
                entity.getPrice(),
                entity.getQuantity(),
                StudioSupport.timestamp(entity.getArchivedAt()),
                entity.getArchivedBy(),
                StudioSupport.timestamp(entity.getCreatedAt()),
                StudioSupport.timestamp(entity.getUpdatedAt()));
    }

    private record Validated(
            UUID productId,
            String name,
            String description,
            UUID imageId,
            String price,
            Integer quantity) {
    }
}
