package ch.oliumbi.platform.jublawoma.stories;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "story_image", schema = "jublawoma")
public class StoryImageEntity {

    @EmbeddedId
    private StoryImageId id;

    @Column(nullable = false)
    private String description;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected StoryImageEntity() {
    }

    public StoryImageId getId() {
        return id;
    }

    public String getDescription() {
        return description;
    }
}
