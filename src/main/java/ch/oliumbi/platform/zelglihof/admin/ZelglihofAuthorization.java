package ch.oliumbi.platform.zelglihof.admin;

import ch.oliumbi.platform.identity.api.ActorResponse;
import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import ch.oliumbi.platform.shared.web.ApiException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Studio authorization for the Zelglihof administration endpoints: either the
 * site manager permission or the cross-site Studio administrator permission.
 */
@Service
public class ZelglihofAuthorization {

    private static final String SITE_PERMISSION = "zelglihof.manage";
    private static final String ADMIN_PERMISSION = "studio.admin";

    private final IdentityAuthorization identity;

    public ZelglihofAuthorization(IdentityAuthorization identity) {
        this.identity = identity;
    }

    public ActorResponse requireManager(String authorization) {
        var actor = identity.requireActor(authorization);
        var permissions = actor.permissions() == null ? List.<String>of() : actor.permissions();
        if (!permissions.contains(SITE_PERMISSION) && !permissions.contains(ADMIN_PERMISSION)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "auth.forbidden",
                    "Missing required permission: " + SITE_PERMISSION + " or " + ADMIN_PERMISSION);
        }
        return actor;
    }

    public static boolean isAdmin(ActorResponse actor) {
        return actor.permissions() != null && actor.permissions().contains(ADMIN_PERMISSION);
    }
}
