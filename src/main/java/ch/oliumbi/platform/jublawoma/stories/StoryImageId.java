package ch.oliumbi.platform.jublawoma.stories;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class StoryImageId implements Serializable {

    @Column(name = "story_id", nullable = false)
    private UUID storyId;

    @Column(name = "image_id", nullable = false)
    private UUID imageId;

    protected StoryImageId() {
    }

    public StoryImageId(UUID storyId, UUID imageId) {
        this.storyId = storyId;
        this.imageId = imageId;
    }

    public UUID getStoryId() {
        return storyId;
    }

    public UUID getImageId() {
        return imageId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof StoryImageId that)) {
            return false;
        }
        return Objects.equals(storyId, that.storyId) && Objects.equals(imageId, that.imageId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(storyId, imageId);
    }
}
