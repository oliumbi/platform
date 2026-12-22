package ch.oliumbi.platform.identity.api;

import ch.oliumbi.platform.shared.web.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class IdentityAuthorization {

    private static final String ADMIN_PERMISSION = "studio.admin";

    private final SessionService sessions;

    public IdentityAuthorization(SessionService sessions) {
        this.sessions = sessions;
    }

    public ActorResponse requireActor(String authorization) {
        return sessions.validate(bearerToken(authorization));
    }

    public ActorResponse requireAdmin(String authorization) {
        var actor = requireActor(authorization);
        if (actor.permissions() == null || !actor.permissions().contains(ADMIN_PERMISSION)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "auth.forbidden",
                    "Missing required permission: " + ADMIN_PERMISSION);
        }
        return actor;
    }

    private static String bearerToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return null;
        }
        return authorization.substring("Bearer ".length()).trim();
    }
}
