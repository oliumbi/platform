package ch.oliumbi.platform.unclet.showcases;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.OffsetDateTime;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "showcase_image", schema = "unclet")
public class ShowcaseImageEntity implements Persistable<ShowcaseImageId> {

    @EmbeddedId
    private ShowcaseImageId id;

    @Column(nullable = false)
    private String description;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Transient
    private boolean isNew = true;

    protected ShowcaseImageEntity() {
    }

    public ShowcaseImageEntity(ShowcaseImageId id,
                               String description,
                               OffsetDateTime createdAt,
                               OffsetDateTime updatedAt) {
        this.id = id;
        this.description = description;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void updateDescription(String description, OffsetDateTime updatedAt) {
        this.description = description;
        this.updatedAt = updatedAt;
    }

    @Override
    public ShowcaseImageId getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.isNew = false;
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
