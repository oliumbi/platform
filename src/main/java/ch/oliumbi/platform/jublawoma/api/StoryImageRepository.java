package ch.oliumbi.platform.jublawoma.api;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface StoryImageRepository extends JpaRepository<StoryImageEntity, StoryImageId> {

    List<StoryImageEntity> findByIdStoryIdOrderByCreatedAtAscIdImageIdAsc(UUID storyId);
}
