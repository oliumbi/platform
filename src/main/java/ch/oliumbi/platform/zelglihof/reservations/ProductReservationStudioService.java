package ch.oliumbi.platform.zelglihof.reservations;

import ch.oliumbi.platform.shared.studio.StudioSupport;
import ch.oliumbi.platform.zelglihof.products.ProductVariantEntity;
import ch.oliumbi.platform.zelglihof.products.ProductVariantRepository;
import ch.oliumbi.platform.zelglihof.reservations.ProductReservationStudioModels.ProductReservationResponse;
import ch.oliumbi.platform.zelglihof.reservations.ProductReservationStudioModels.ReservationCancelRequest;
import ch.oliumbi.platform.zelglihof.reservations.ProductReservationStudioModels.ReservationStatusInput;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductReservationStudioService {

    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "createdAt",
            "updatedAt", "updatedAt",
            "name", "name",
            "status", "status",
            "productId", "productId",
            "productName", "productName",
            "variantName", "variantName",
            "id", "id");

    private final ProductReservationRepository reservations;
    private final ProductVariantRepository variants;

    public ProductReservationStudioService(ProductReservationRepository reservations,
                                           ProductVariantRepository variants) {
        this.reservations = reservations;
        this.variants = variants;
    }

    @Transactional(readOnly = true)
    public PagedModel<ProductReservationResponse> list(String productId,
                                                       String page,
                                                       String size,
                                                       String search,
                                                       String sort) {
        var pageRequest = StudioSupport.pageRequest(page, size, sort, SORTS, "createdAt", true, "id");
        var parent = StudioSupport.parseOptionalUuid(productId, "productId");
        var searchValue = StudioSupport.search(search);
        var result = reservations.findAll(scopeSpec(parent, searchValue), pageRequest);
        return new PagedModel<>(result.map(ProductReservationStudioService::response));
    }

    @Transactional(readOnly = true)
    public ProductReservationResponse get(UUID id) {
        return reservations.findById(id)
                .map(ProductReservationStudioService::response)
                .orElseThrow(() -> StudioSupport.notFound("Reservation not found"));
    }

    @Transactional
    public ProductReservationResponse updateStatus(UUID id,
                                                   ReservationStatusInput input,
                                                   String expectedUpdatedAt) {
        if ("cancelled".equals(input.status())) {
            throw StudioSupport.forbidden(
                    "Reservations are cancelled through the dedicated cancellation action");
        }
        var entity = reservations.findLockedById(id)
                .orElseThrow(() -> StudioSupport.notFound("Reservation not found"));
        if ("cancelled".equals(entity.getStatus())) {
            throw StudioSupport.forbidden("Cancelled reservations cannot change status");
        }
        var expected = StudioSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        if (!StudioSupport.sameInstant(entity.getUpdatedAt(), expected)) {
            throw StudioSupport.conflict();
        }
        entity.updateStatus(input.status(), StudioSupport.nextTimestamp(entity.getUpdatedAt()));
        return response(save(entity));
    }

    @Transactional
    public ProductReservationResponse cancel(UUID id, ReservationCancelRequest request, String actor) {
        var expected = StudioSupport.parseTimestamp(request.updatedAt(), "updatedAt");
        var reservation = reservations.findLockedById(id)
                .orElseThrow(() -> StudioSupport.notFound("Reservation not found"));
        if (!StudioSupport.sameInstant(reservation.getUpdatedAt(), expected)) {
            throw StudioSupport.conflict();
        }
        requireCancellableStatus(reservation.getStatus());

        // The variant row lock serializes stock restoration with concurrent
        // reservations and cancellations before deciding whether to restore.
        var lockedVariant = lockVariant(reservation);
        var restoreStock = shouldRestoreStock(reservation, lockedVariant);
        var now = StudioSupport.nextTimestamp(reservation.getUpdatedAt());
        if (restoreStock) {
            var variant = lockedVariant.orElseThrow();
            variant.setQuantity(variant.getQuantity() + reservation.getQuantity());
            variant.setUpdatedAt(now);
        }
        reservation.cancel(actor, request.reason(), restoreStock, now);
        return response(save(reservation));
    }

    @Transactional
    public void delete(UUID id) {
        throw StudioSupport.forbidden("Reservation history cannot be deleted");
    }

    private void requireCancellableStatus(String status) {
        if (!"new".equals(status) && !"in-progress".equals(status)) {
            throw StudioSupport.forbidden("cancelled".equals(status)
                    ? "Reservation is already cancelled"
                    : "Only new or in-progress reservations can be cancelled");
        }
    }

    private Optional<ProductVariantEntity> lockVariant(ProductReservationEntity reservation) {
        if (reservation.getVariantQuantity() == null || reservation.getProductVariantId() == null) {
            return Optional.empty();
        }
        return variants.findLockedById(reservation.getProductVariantId());
    }

    private static boolean shouldRestoreStock(ProductReservationEntity reservation,
                                              Optional<ProductVariantEntity> lockedVariant) {
        return reservation.getVariantQuantity() != null
                && lockedVariant.isPresent()
                && lockedVariant.get().getQuantity() != null;
    }

    private ProductReservationEntity save(ProductReservationEntity entity) {
        try {
            return reservations.saveAndFlush(entity);
        } catch (DataIntegrityViolationException exception) {
            StudioSupport.translateIntegrity(exception);
            return entity;
        }
    }

    private static Specification<ProductReservationEntity> scopeSpec(UUID productId, String search) {
        return (root, query, builder) -> {
            var scoped = productId == null
                    ? builder.conjunction()
                    : builder.equal(root.get("productId"), productId);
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

    private static ProductReservationResponse response(ProductReservationEntity entity) {
        return new ProductReservationResponse(
                StudioSupport.uuid(entity.getId()),
                StudioSupport.uuid(entity.getProductId()),
                StudioSupport.uuid(entity.getProductVariantId()),
                entity.getProductName(),
                entity.getVariantName(),
                entity.getVariantDescription(),
                entity.getVariantQuantity(),
                entity.getVariantPrice(),
                entity.getName(),
                entity.getPhone(),
                entity.getEmail(),
                entity.getQuantity(),
                entity.getNote(),
                entity.getStatus(),
                StudioSupport.timestamp(entity.getCancelledAt()),
                entity.getCancelledBy(),
                entity.getCancellationReason(),
                entity.isStockRestored(),
                StudioSupport.uuid(entity.getSubmissionId()),
                StudioSupport.timestamp(entity.getCreatedAt()),
                StudioSupport.timestamp(entity.getUpdatedAt()));
    }
}
