package ch.oliumbi.platform.unclet.showcases;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShowcaseRepository extends JpaRepository<ShowcaseEntity, UUID> {

    Page<ShowcaseEntity> findByPublishedTrueAndPublishedOnLessThanEqual(LocalDate publishedOn, Pageable pageable);

    Optional<ShowcaseEntity> findBySlugAndPublishedTrueAndPublishedOnLessThanEqual(String slug, LocalDate publishedOn);
}
