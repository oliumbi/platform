package ch.oliumbi.platform.identity.data;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class AccountPermissionId implements Serializable {

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "permission", nullable = false)
    private String permission;

    protected AccountPermissionId() {
    }

    public AccountPermissionId(UUID accountId, String permission) {
        this.accountId = accountId;
        this.permission = permission;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public String getPermission() {
        return permission;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof AccountPermissionId that)) {
            return false;
        }
        return Objects.equals(accountId, that.accountId) && Objects.equals(permission, that.permission);
    }

    @Override
    public int hashCode() {
        return Objects.hash(accountId, permission);
    }
}
