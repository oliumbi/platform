package ch.oliumbi.platform.jublawoma.stories;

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

public interface StoryRepository extends JpaRepository<StoryEntity, UUID> {

    Page<StoryEntity> findByPublishedTrueAndPublishedOnLessThanEqual(LocalDate publishedOn, Pageable pageable);

    Optional<StoryEntity> findBySlugAndPublishedTrueAndPublishedOnLessThanEqual(String slug, LocalDate publishedOn);

    @Query("""
            SELECT s FROM StoryEntity s
            WHERE LOWER(s.title) LIKE LOWER(:pattern) ESCAPE '\\'
            """)
    Page<StoryEntity> searchByTitle(@Param("pattern") String pattern, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<StoryEntity> findLockedById(UUID id);
}
