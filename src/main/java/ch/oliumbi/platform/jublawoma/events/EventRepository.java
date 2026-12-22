package ch.oliumbi.platform.jublawoma.events;

import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventRepository extends JpaRepository<EventEntity, UUID> {

    Page<EventEntity> findByEndsOnGreaterThanEqual(LocalDate endsOn, Pageable pageable);
}
