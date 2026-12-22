package ch.oliumbi.platform.jublawoma.stories;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StoryImageRepository extends JpaRepository<StoryImageEntity, StoryImageId> {

    List<StoryImageEntity> findByIdStoryIdOrderByCreatedAtAscIdImageIdAsc(UUID storyId);

    Page<StoryImageEntity> findByIdStoryId(UUID storyId, Pageable pageable);

    @Query("""
            SELECT s FROM StoryImageEntity s
            WHERE s.id.storyId = :storyId
              AND LOWER(s.description) LIKE LOWER(:pattern) ESCAPE '\\'
            """)
    Page<StoryImageEntity> searchByStoryId(@Param("storyId") UUID storyId,
                                           @Param("pattern") String pattern,
                                           Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<StoryImageEntity> findLockedById(StoryImageId id);
}
