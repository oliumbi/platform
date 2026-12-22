package ch.oliumbi.platform.identity.data;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "account_permission", schema = "identity")
public class AccountPermissionEntity {

    @EmbeddedId
    private AccountPermissionId id;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected AccountPermissionEntity() {
    }

    public AccountPermissionEntity(UUID accountId, String permission) {
        this.id = new AccountPermissionId(accountId, permission);
    }

    public AccountPermissionId getId() {
        return id;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
