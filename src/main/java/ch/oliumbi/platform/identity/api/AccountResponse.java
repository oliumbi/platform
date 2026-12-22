package ch.oliumbi.platform.identity.api;

import ch.oliumbi.platform.identity.data.AccountEntity;
import java.time.Instant;
import java.util.UUID;

public record AccountResponse(
        UUID id,
        String name,
        String email,
        boolean enabled,
        Instant createdAt,
        Instant updatedAt) {

    public static AccountResponse fromAccount(AccountEntity account) {
        return new AccountResponse(
                account.getId(),
                account.getName(),
                account.getEmail(),
                account.isEnabled(),
                account.getCreatedAt(),
                account.getUpdatedAt());
    }
}
