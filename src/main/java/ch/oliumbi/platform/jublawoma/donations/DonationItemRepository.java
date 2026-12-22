package ch.oliumbi.platform.jublawoma.donations;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DonationItemRepository extends JpaRepository<DonationItemEntity, UUID> {

    Page<DonationItemEntity> findByDonationId(UUID donationId, Pageable pageable);

    @Query("""
            SELECT i FROM DonationItemEntity i
            WHERE i.donationId = :donationId
              AND LOWER(i.name) LIKE LOWER(:pattern) ESCAPE '\\'
            """)
    Page<DonationItemEntity> searchByName(@Param("donationId") UUID donationId,
                                          @Param("pattern") String pattern,
                                          Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<DonationItemEntity> findLockedById(UUID id);
}
