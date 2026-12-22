package ch.oliumbi.platform.zelglihof.articles;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "article", schema = "zelglihof")
public class ArticleEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Transient
    private boolean newEntity = true;

    @Column(nullable = false)
    private String slug;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String description;

    @Column(name = "image_id")
    private UUID imageId;

    @Column(nullable = false)
    private String body;

    @Column(nullable = false)
    private boolean published;

    @Column(name = "published_on")
    private LocalDate publishedOn;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected ArticleEntity() {
    }

    public ArticleEntity(UUID id,
                         String slug,
                         String title,
                         String description,
                         UUID imageId,
                         String body,
                         boolean published,
                         LocalDate publishedOn,
                         OffsetDateTime createdAt,
                         OffsetDateTime updatedAt) {
        this.id = id;
        this.slug = slug;
        this.title = title;
        this.description = description;
        this.imageId = imageId;
        this.body = body;
        this.published = published;
        this.publishedOn = publishedOn;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void update(String slug,
                       String title,
                       String description,
                       UUID imageId,
                       String body,
                       boolean published,
                       LocalDate publishedOn,
                       OffsetDateTime updatedAt) {
        this.slug = slug;
        this.title = title;
        this.description = description;
        this.imageId = imageId;
        this.body = body;
        this.published = published;
        this.publishedOn = publishedOn;
        this.updatedAt = updatedAt;
    }

    @PostLoad
    @PostPersist
    private void markPersisted() {
        newEntity = false;
    }

    @Override
    public boolean isNew() {
        return newEntity;
    }

    public UUID getId() {
        return id;
    }

    public String getSlug() {
        return slug;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public UUID getImageId() {
        return imageId;
    }

    public String getBody() {
        return body;
    }

    public boolean isPublished() {
        return published;
    }

    public LocalDate getPublishedOn() {
        return publishedOn;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
