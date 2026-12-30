package ch.oliumbi.platform.jublawoma.stories;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.assets.api.ImageSummary;
import ch.oliumbi.platform.shared.studio.DatabaseClock;
import ch.oliumbi.platform.shared.web.ApiException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StoriesService {

    private static final int PAGE_SIZE = 30;

    private final StoryRepository stories;
    private final StoryImageRepository storyImages;
    private final AssetsService assets;
    private final DatabaseClock clock;

    public StoriesService(
            StoryRepository stories, StoryImageRepository storyImages, AssetsService assets, DatabaseClock clock) {
        this.stories = stories;
        this.storyImages = storyImages;
        this.assets = assets;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public StoriesResponse page(int page) {
        if (page < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", "page must not be negative");
        }
        var result = stories.findByPublishedTrueAndPublishedOnLessThanEqual(
                clock.currentDate(),
                PageRequest.of(page, PAGE_SIZE, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id"))));
        var images = assets.publicImages(result.getContent().stream()
                .map(StoryEntity::getImageId)
                .filter(Objects::nonNull)
                .toList());
        return new StoriesResponse(
                result.getContent().stream()
                        .map(story -> summary(story, assets.find(images, story.getImageId())))
                        .toList(),
                result.hasNext() ? result.getNumber() + 1 : null);
    }

    @Transactional(readOnly = true)
    public StoryDetail detail(String slug) {
        var story = stories.findBySlugAndPublishedTrueAndPublishedOnLessThanEqual(slug, clock.currentDate())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "resource.not_found", "Story not found"));
        var descriptions = galleryDescriptions(story.getId());
        var publicImages = assets.publicImages(candidateImageIds(story, descriptions));
        var gallery = gallery(descriptions, publicImages);
        var cover = coverImage(story, publicImages, gallery);
        var coverId = cover == null ? null : cover.id();
        var remainingGallery =
                gallery.stream().filter(image -> !image.id().equals(coverId)).toList();
        return new StoryDetail(
                story.getId().toString(),
                story.getSlug(),
                story.getTitle(),
                story.getDescription(),
                story.getPublishedOn() == null ? null : story.getPublishedOn().toString(),
                cover,
                story.getBody(),
                story.getAuthor(),
                remainingGallery);
    }

    private LinkedHashMap<UUID, String> galleryDescriptions(UUID storyId) {
        // One gallery entry per image and the first row wins; the primary key
        // already prevents duplicates, but the read stays defensive like the
        // public story reference.
        var descriptions = new LinkedHashMap<UUID, String>();
        for (var attached : storyImages.findByIdStoryIdOrderByCreatedAtAscIdImageIdAsc(storyId)) {
            descriptions.putIfAbsent(attached.getId().getImageId(), attached.getDescription());
        }
        return descriptions;
    }

    private static List<UUID> candidateImageIds(StoryEntity story, Map<UUID, String> descriptions) {
        var candidateIds = new ArrayList<UUID>(descriptions.keySet());
        if (story.getImageId() != null) {
            candidateIds.add(story.getImageId());
        }
        return candidateIds;
    }

    private static List<ImageSummary> gallery(Map<UUID, String> descriptions, Map<UUID, ImageSummary> publicImages) {
        // Cover alt comes from the canonical public image; gallery alt comes
        // from the story's own description. Non-public images are hidden.
        return descriptions.entrySet().stream()
                .filter(entry -> publicImages.containsKey(entry.getKey()))
                .map(entry -> new ImageSummary(entry.getKey().toString(), entry.getValue()))
                .toList();
    }

    private ImageSummary coverImage(
            StoryEntity story, Map<UUID, ImageSummary> publicImages, List<ImageSummary> gallery) {
        var cover = assets.find(publicImages, story.getImageId());
        if (cover == null && !gallery.isEmpty()) {
            return gallery.getFirst();
        }
        return cover;
    }

    private static StorySummary summary(StoryEntity story, ImageSummary image) {
        return new StorySummary(
                story.getId().toString(),
                story.getSlug(),
                story.getTitle(),
                story.getDescription(),
                story.getPublishedOn() == null ? null : story.getPublishedOn().toString(),
                image);
    }
}
