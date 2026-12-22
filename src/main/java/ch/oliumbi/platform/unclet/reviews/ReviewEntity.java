package ch.oliumbi.platform.unclet.reviews;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "review", schema = "unclet")
public class ReviewEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(nullable = false)
    private int stars;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, columnDefinition = "text")
    private String description;

    @Column(nullable = false)
    private boolean visible;

    @Column(name = "submission_id")
    private UUID submissionId;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Transient
    private boolean isNew = true;

    protected ReviewEntity() {
    }

    public ReviewEntity(UUID id,
                        int stars,
                        String name,
                        String description,
                        boolean visible,
                        UUID submissionId,
                        OffsetDateTime createdAt,
                        OffsetDateTime updatedAt) {
        this.id = id;
        this.stars = stars;
        this.name = name;
        this.description = description;
        this.visible = visible;
        this.submissionId = submissionId;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void update(int stars,
                       String name,
                       String description,
                       boolean visible,
                       OffsetDateTime updatedAt) {
        this.stars = stars;
        this.name = name;
        this.description = description;
        this.visible = visible;
        this.updatedAt = updatedAt;
    }

    @Override
    public UUID getId() {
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

    public int getStars() {
        return stars;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public boolean isVisible() {
        return visible;
    }

    public UUID getSubmissionId() {
        return submissionId;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
