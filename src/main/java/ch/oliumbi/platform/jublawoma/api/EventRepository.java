package ch.oliumbi.platform.jublawoma.api;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.UUID;

public interface EventRepository extends JpaRepository<EventEntity, UUID> {

    Page<EventEntity> findByEndsOnGreaterThanEqual(LocalDate endsOn, Pageable pageable);
}
