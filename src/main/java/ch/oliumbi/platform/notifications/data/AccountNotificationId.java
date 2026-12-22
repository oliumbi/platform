package ch.oliumbi.platform.notifications.data;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class AccountNotificationId implements Serializable {

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(nullable = false, columnDefinition = "text")
    private String event;

    protected AccountNotificationId() {
    }

    public AccountNotificationId(UUID accountId, String event) {
        this.accountId = accountId;
        this.event = event;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public String getEvent() {
        return event;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof AccountNotificationId that)) {
            return false;
        }
        return Objects.equals(accountId, that.accountId) && Objects.equals(event, that.event);
    }

    @Override
    public int hashCode() {
        return Objects.hash(accountId, event);
    }
}
