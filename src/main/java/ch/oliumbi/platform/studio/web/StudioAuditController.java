package ch.oliumbi.platform.studio.web;

import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import ch.oliumbi.platform.shared.web.ApiException;
import ch.oliumbi.platform.studio.api.AuditEventResponse;
import ch.oliumbi.platform.studio.audit.AuditService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/studio/audit")
public class StudioAuditController {

    private final AuditService audits;
    private final IdentityAuthorization authorization;

    public StudioAuditController(AuditService audits, IdentityAuthorization authorization) {
        this.audits = audits;
        this.authorization = authorization;
    }

    @GetMapping
    public List<AuditEventResponse> list(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(required = false) String site,
            @RequestParam(defaultValue = "200") int limit) {
        this.authorization.requireAdmin(authorization);
        var scope = site == null || site.isBlank() ? null : site.trim();
        if (scope != null && !AuditService.SCOPES.contains(scope)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", "Invalid site");
        }
        return audits.list(scope, limit);
    }
}
