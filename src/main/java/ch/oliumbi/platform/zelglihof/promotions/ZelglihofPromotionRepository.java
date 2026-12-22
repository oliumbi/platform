package ch.oliumbi.platform.zelglihof.promotions;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ZelglihofPromotionRepository extends JpaRepository<PromotionEntity, UUID>,
        JpaSpecificationExecutor<PromotionEntity> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM ZelglihofPromotionEntity p WHERE p.id = :id")
    Optional<PromotionEntity> findLockedById(@Param("id") UUID id);
}
