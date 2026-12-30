package ch.oliumbi.platform.identity.web;

import ch.oliumbi.platform.identity.api.AuditRecorder;
import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import ch.oliumbi.platform.identity.api.PermissionGrantRequest;
import ch.oliumbi.platform.identity.api.PermissionRevokeRequest;
import ch.oliumbi.platform.identity.api.PermissionService;
import ch.oliumbi.platform.shared.web.ApiException;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/studio/accounts/{accountId}/permissions")
public class StudioPermissionController {

    private static final String AUDIT_SITE = "studio";

    private final PermissionService permissions;
    private final IdentityAuthorization authorization;
    private final AuditRecorder audits;

    public StudioPermissionController(
            PermissionService permissions, IdentityAuthorization authorization, AuditRecorder audits) {
        this.permissions = permissions;
        this.authorization = authorization;
        this.audits = audits;
    }

    @PutMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void grant(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID accountId,
            @Valid @RequestBody PermissionGrantRequest request) {
        var actor = this.authorization.requireAdmin(authorization);
        permissions.grant(accountId, request);
        audits.record(
                actor,
                AUDIT_SITE,
                "permission.grant",
                "account",
                accountId.toString(),
                request.permission().trim());
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID accountId,
            @Valid @RequestBody PermissionRevokeRequest request) {
        var actor = this.authorization.requireAdmin(authorization);
        if (actor.id().equals(accountId)
                && request.permission() != null
                && request.permission().trim().equalsIgnoreCase("studio.admin")) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN, "auth.forbidden", "Cannot remove your own administrator permission");
        }
        permissions.revoke(accountId, request);
        audits.record(
                actor,
                AUDIT_SITE,
                "permission.revoke",
                "account",
                accountId.toString(),
                request.permission().trim());
    }
}
