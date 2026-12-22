package ch.oliumbi.platform.jublawoma.events;

import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventRepository extends JpaRepository<EventEntity, UUID> {

    Page<EventEntity> findByEndsOnGreaterThanEqual(LocalDate endsOn, Pageable pageable);

    @Query("""
            SELECT e FROM EventEntity e
            WHERE LOWER(e.name) LIKE LOWER(:pattern) ESCAPE '\\'
            """)
    Page<EventEntity> searchByName(@Param("pattern") String pattern, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<EventEntity> findLockedById(UUID id);
}
