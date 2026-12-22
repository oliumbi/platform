package ch.oliumbi.platform.jublawoma.api;

import ch.oliumbi.platform.assets.AssetsService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Objects;

@Service
public class StoriesService {

    private static final int PAGE_SIZE = 30;

    private final StoryRepository stories;
    private final AssetsService assets;

    public StoriesService(StoryRepository stories, AssetsService assets) {
        this.stories = stories;
        this.assets = assets;
    }

    @Transactional(readOnly = true)
    public StoriesResponse page(int page) {
        var result = stories.findByPublishedTrueAndPublishedOnLessThanEqual(
                LocalDate.now(),
                PageRequest.of(page, PAGE_SIZE, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id"))));
        var images = assets.publicImages(result.getContent().stream()
                .map(StoryEntity::getImageId)
                .filter(Objects::nonNull)
                .toList());
        return new StoriesResponse(result.getContent().stream()
                .map(story -> summary(story, assets.find(images, story.getImageId())))
                .toList(), result.hasNext() ? result.getNumber() + 1 : null);
    }

    private static StorySummary summary(StoryEntity story, ch.oliumbi.platform.assets.ImageSummary image) {
        return new StorySummary(
                story.getId().toString(),
                story.getSlug(),
                story.getTitle(),
                story.getDescription(),
                story.getPublishedOn() == null ? null : story.getPublishedOn().toString(),
                image);
    }
}
