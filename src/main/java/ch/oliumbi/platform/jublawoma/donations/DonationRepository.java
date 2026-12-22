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

public interface DonationRepository extends JpaRepository<DonationEntity, UUID> {

    @Query("""
            SELECT d FROM DonationEntity d
            WHERE LOWER(d.title) LIKE LOWER(:pattern) ESCAPE '\\'
            """)
    Page<DonationEntity> searchByTitle(@Param("pattern") String pattern, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<DonationEntity> findLockedById(UUID id);
}
