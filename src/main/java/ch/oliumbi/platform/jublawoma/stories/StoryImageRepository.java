package ch.oliumbi.platform.jublawoma.stories;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoryImageRepository extends JpaRepository<StoryImageEntity, StoryImageId> {

    List<StoryImageEntity> findByIdStoryIdOrderByCreatedAtAscIdImageIdAsc(UUID storyId);
}
