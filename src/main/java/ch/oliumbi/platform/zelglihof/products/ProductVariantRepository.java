package ch.oliumbi.platform.zelglihof.products;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductVariantRepository extends JpaRepository<ProductVariantEntity, UUID>,
        JpaSpecificationExecutor<ProductVariantEntity> {

    // Row lock serializes concurrent fills; archived products/variants are
    // excluded so they behave like an unknown variant at the public boundary.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT v FROM ProductVariantEntity v
            JOIN FETCH v.product p
            WHERE v.id = :variantId
              AND p.id = :productId
              AND v.archivedAt IS NULL
              AND p.archivedAt IS NULL
            """)
    Optional<ProductVariantEntity> lockForReservation(@Param("productId") UUID productId,
                                                      @Param("variantId") UUID variantId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT v FROM ProductVariantEntity v WHERE v.id = :id")
    Optional<ProductVariantEntity> findLockedById(@Param("id") UUID id);
}
