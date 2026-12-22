package ch.oliumbi.platform.jublawoma.members;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "member", schema = "jublawoma")
public class MemberEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private boolean leadership;

    @Column(name = "image_id")
    private UUID imageId;

    @Column(name = "group_name", nullable = false)
    private String groupName;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Transient
    private boolean newEntity;

    protected MemberEntity() {
    }

    public MemberEntity(UUID id,
                        String name,
                        boolean leadership,
                        UUID imageId,
                        String groupName,
                        OffsetDateTime createdAt,
                        OffsetDateTime updatedAt) {
        this.id = id;
        this.name = name;
        this.leadership = leadership;
        this.imageId = imageId;
        this.groupName = groupName;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.newEntity = true;
    }

    @Override
    public boolean isNew() {
        return newEntity;
    }

    public void update(String name,
                       boolean leadership,
                       UUID imageId,
                       String groupName,
                       OffsetDateTime updatedAt) {
        this.name = name;
        this.leadership = leadership;
        this.imageId = imageId;
        this.groupName = groupName;
        this.updatedAt = updatedAt;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public boolean isLeadership() {
        return leadership;
    }

    public UUID getImageId() {
        return imageId;
    }

    public String getGroupName() {
        return groupName;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
