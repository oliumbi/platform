package ch.oliumbi.platform.studio.web;

import ch.oliumbi.platform.identity.api.SessionService;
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
@RequestMapping("/api/v1/admin/audit")
public class AuditController {

    private final AuditService audits;
    private final SessionService sessions;

    public AuditController(AuditService audits, SessionService sessions) {
        this.audits = audits;
        this.sessions = sessions;
    }

    @GetMapping
    public List<AuditEventResponse> list(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(required = false) String site,
            @RequestParam(defaultValue = "200") int limit) {
        var actor = sessions.validate(bearer(authorization));
        if (!actor.permissions().contains("studio.admin")) {
            throw new ApiException(HttpStatus.FORBIDDEN, "auth.forbidden", "Not authorized");
        }
        var scope = site == null || site.isBlank() ? null : site.trim();
        if (scope != null && !AuditService.SCOPES.contains(scope)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", "Invalid site");
        }
        return audits.list(scope, limit);
    }

    private static String bearer(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return null;
        }
        return authorization.substring("Bearer ".length()).trim();
    }
}
