package ch.oliumbi.platform.unclet.showcases;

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
@Table(name = "showcase", schema = "unclet")
public class ShowcaseEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String slug;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String location;

    @Column(name = "guest_count", nullable = false)
    private int guestCount;

    @Column(name = "image_id")
    private UUID imageId;

    @Column(nullable = false)
    private boolean published;

    @Column(name = "published_on")
    private LocalDate publishedOn;

    @Column(columnDefinition = "text")
    private String body;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Transient
    private boolean isNew = true;

    protected ShowcaseEntity() {
    }

    public ShowcaseEntity(UUID id,
                          String slug,
                          String title,
                          String location,
                          int guestCount,
                          UUID imageId,
                          boolean published,
                          LocalDate publishedOn,
                          String body,
                          OffsetDateTime createdAt,
                          OffsetDateTime updatedAt) {
        this.id = id;
        this.slug = slug;
        this.title = title;
        this.location = location;
        this.guestCount = guestCount;
        this.imageId = imageId;
        this.published = published;
        this.publishedOn = publishedOn;
        this.body = body;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void update(String slug,
                       String title,
                       String location,
                       int guestCount,
                       UUID imageId,
                       boolean published,
                       LocalDate publishedOn,
                       String body,
                       OffsetDateTime updatedAt) {
        this.slug = slug;
        this.title = title;
        this.location = location;
        this.guestCount = guestCount;
        this.imageId = imageId;
        this.published = published;
        this.publishedOn = publishedOn;
        this.body = body;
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

    public String getSlug() {
        return slug;
    }

    public String getTitle() {
        return title;
    }

    public String getLocation() {
        return location;
    }

    public int getGuestCount() {
        return guestCount;
    }

    public UUID getImageId() {
        return imageId;
    }

    public boolean isPublished() {
        return published;
    }

    public LocalDate getPublishedOn() {
        return publishedOn;
    }

    public String getBody() {
        return body;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
