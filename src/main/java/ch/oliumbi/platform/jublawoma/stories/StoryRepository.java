package ch.oliumbi.platform.jublawoma.stories;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoryRepository extends JpaRepository<StoryEntity, UUID> {

    Page<StoryEntity> findByPublishedTrueAndPublishedOnLessThanEqual(LocalDate publishedOn, Pageable pageable);

    Optional<StoryEntity> findBySlugAndPublishedTrueAndPublishedOnLessThanEqual(String slug, LocalDate publishedOn);
}
