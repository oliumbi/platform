package ch.oliumbi.platform.jublawoma.stories;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "story", schema = "jublawoma")
public class StoryEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String slug;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String description;

    @Column(nullable = false)
    private String author;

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

    @Transient
    private boolean newEntity;

    protected StoryEntity() {
    }

    public StoryEntity(UUID id,
                       String slug,
                       String title,
                       String description,
                       String author,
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
        this.author = author;
        this.imageId = imageId;
        this.body = body;
        this.published = published;
        this.publishedOn = publishedOn;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.newEntity = true;
    }

    @Override
    public boolean isNew() {
        return newEntity;
    }

    public void update(String slug,
                       String title,
                       String description,
                       String author,
                       UUID imageId,
                       String body,
                       boolean published,
                       LocalDate publishedOn,
                       OffsetDateTime updatedAt) {
        this.slug = slug;
        this.title = title;
        this.description = description;
        this.author = author;
        this.imageId = imageId;
        this.body = body;
        this.published = published;
        this.publishedOn = publishedOn;
        this.updatedAt = updatedAt;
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

    public String getAuthor() {
        return author;
    }

    public String getBody() {
        return body;
    }

    public UUID getImageId() {
        return imageId;
    }

    public LocalDate getPublishedOn() {
        return publishedOn;
    }

    public boolean isPublished() {
        return published;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
