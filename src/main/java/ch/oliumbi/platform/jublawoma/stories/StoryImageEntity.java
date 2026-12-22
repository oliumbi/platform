package ch.oliumbi.platform.jublawoma.stories;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.OffsetDateTime;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "story_image", schema = "jublawoma")
public class StoryImageEntity implements Persistable<StoryImageId> {

    @EmbeddedId
    private StoryImageId id;

    @Column(nullable = false)
    private String description;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Transient
    private boolean newEntity;

    protected StoryImageEntity() {
    }

    public StoryImageEntity(StoryImageId id, String description, OffsetDateTime createdAt, OffsetDateTime updatedAt) {
        this.id = id;
        this.description = description;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.newEntity = true;
    }

    @Override
    public boolean isNew() {
        return newEntity;
    }

    public void updateDescription(String description, OffsetDateTime updatedAt) {
        this.description = description;
        this.updatedAt = updatedAt;
    }

    public StoryImageId getId() {
        return id;
    }

    public String getDescription() {
        return description;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
