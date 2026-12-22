package ch.oliumbi.platform.jublawoma.events;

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
@Table(name = "event", schema = "jublawoma")
public class EventEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String name;

    private String description;

    @Column(nullable = false)
    private String location;

    @Column(name = "image_id")
    private UUID imageId;

    @Column(name = "starts_on", nullable = false)
    private LocalDate startsOn;

    @Column(name = "ends_on", nullable = false)
    private LocalDate endsOn;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Transient
    private boolean newEntity;

    protected EventEntity() {
    }

    public EventEntity(UUID id,
                       String name,
                       String description,
                       String location,
                       UUID imageId,
                       LocalDate startsOn,
                       LocalDate endsOn,
                       OffsetDateTime createdAt,
                       OffsetDateTime updatedAt) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.location = location;
        this.imageId = imageId;
        this.startsOn = startsOn;
        this.endsOn = endsOn;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.newEntity = true;
    }

    @Override
    public boolean isNew() {
        return newEntity;
    }

    public void update(String name,
                       String description,
                       String location,
                       UUID imageId,
                       LocalDate startsOn,
                       LocalDate endsOn,
                       OffsetDateTime updatedAt) {
        this.name = name;
        this.description = description;
        this.location = location;
        this.imageId = imageId;
        this.startsOn = startsOn;
        this.endsOn = endsOn;
        this.updatedAt = updatedAt;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getLocation() {
        return location;
    }

    public UUID getImageId() {
        return imageId;
    }

    public LocalDate getStartsOn() {
        return startsOn;
    }

    public LocalDate getEndsOn() {
        return endsOn;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
