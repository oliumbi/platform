package ch.oliumbi.platform.jublawoma.members;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "member", schema = "jublawoma")
public class MemberEntity {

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

    protected MemberEntity() {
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
}
