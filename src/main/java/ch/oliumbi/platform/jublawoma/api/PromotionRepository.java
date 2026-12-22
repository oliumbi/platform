package ch.oliumbi.platform.jublawoma.api;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.OffsetDateTime;
import java.util.UUID;

public interface PromotionRepository extends JpaRepository<PromotionEntity, UUID> {

    Page<PromotionEntity> findByStartsAtLessThanEqualAndEndsAtGreaterThanEqual(
            OffsetDateTime startsAt,
            OffsetDateTime endsAt,
            Pageable pageable);
}
