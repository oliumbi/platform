package ch.oliumbi.platform.notifications.data;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "account_notification", schema = "studio")
public class AccountNotificationEntity {

    @EmbeddedId
    private AccountNotificationId id;

    @Column(name = "in_app", nullable = false)
    private boolean inApp;

    @Column(name = "email", nullable = false)
    private boolean emailEnabled;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected AccountNotificationEntity() {
    }

    public AccountNotificationEntity(UUID accountId, String event, boolean inApp, boolean emailEnabled,
                                     OffsetDateTime now) {
        this.id = new AccountNotificationId(accountId, event);
        this.inApp = inApp;
        this.emailEnabled = emailEnabled;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void update(boolean inApp, boolean emailEnabled, OffsetDateTime now) {
        this.inApp = inApp;
        this.emailEnabled = emailEnabled;
        this.updatedAt = now;
    }

    public AccountNotificationId getId() {
        return id;
    }

    public UUID getAccountId() {
        return id.getAccountId();
    }

    public String getEvent() {
        return id.getEvent();
    }

    public boolean isInApp() {
        return inApp;
    }

    public boolean isEmailEnabled() {
        return emailEnabled;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
