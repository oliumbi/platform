package ch.oliumbi.platform.identity;

import ch.oliumbi.platform.shared.web.ApiException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class PermissionService {

    private final AccountRepository accounts;
    private final AccountPermissionRepository permissions;
    private final IdentityInputNormalizer normalizer;

    public PermissionService(AccountRepository accounts,
                             AccountPermissionRepository permissions,
                             IdentityInputNormalizer normalizer) {
        this.accounts = accounts;
        this.permissions = permissions;
        this.normalizer = normalizer;
    }

    @Transactional
    public void grant(UUID accountId, PermissionGrantRequest request) {
        accounts.findLockedById(accountId).orElseThrow(PermissionService::notFound);

        var permission = normalizer.normalizePermission(request.permission());
        try {
            permissions.grantIfAbsent(accountId, permission, Instant.now());
        } catch (DataIntegrityViolationException alreadyGranted) {
            // Granting is idempotent: a residual violation means the permission already
            // exists (or raced with a concurrent grant), which is the requested end state.
        }
    }

    @Transactional
    public void revoke(UUID accountId, PermissionRevokeRequest request) {
        accounts.findLockedById(accountId).orElseThrow(PermissionService::notFound);

        var permission = normalizer.normalizePermission(request.permission());
        permissions.deleteById(new AccountPermissionId(accountId, permission));
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "identity.not_found", "Account not found");
    }
}
