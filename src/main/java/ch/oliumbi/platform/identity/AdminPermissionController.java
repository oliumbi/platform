package ch.oliumbi.platform.identity;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/accounts/{accountId}/permissions")
public class AdminPermissionController {

    private final PermissionService permissions;
    private final IdentityAuthorization authorization;

    public AdminPermissionController(PermissionService permissions, IdentityAuthorization authorization) {
        this.permissions = permissions;
        this.authorization = authorization;
    }

    @PutMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void grant(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID accountId,
            @Valid @RequestBody PermissionGrantRequest request) {
        this.authorization.requireAdmin(authorization);
        permissions.grant(accountId, request);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID accountId,
            @Valid @RequestBody PermissionRevokeRequest request) {
        this.authorization.requireAdmin(authorization);
        permissions.revoke(accountId, request);
    }
}
