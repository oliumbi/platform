package ch.oliumbi.platform.jublawoma.promotions;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PromotionRepository extends JpaRepository<PromotionEntity, UUID> {

    Page<PromotionEntity> findByStartsAtLessThanEqualAndEndsAtGreaterThanEqual(
            OffsetDateTime startsAt,
            OffsetDateTime endsAt,
            Pageable pageable);
}
