package ch.oliumbi.platform.jublawoma.admin;

import ch.oliumbi.platform.identity.api.ActorResponse;
import ch.oliumbi.platform.identity.api.SessionService;
import ch.oliumbi.platform.shared.web.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class JublawomaAdminAuthorization implements HandlerInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String ADMIN_PERMISSION = "studio.admin";
    private static final String SITE_PERMISSION = "jublawoma.manage";
    private static final String ACTOR_ATTRIBUTE = JublawomaAdminAuthorization.class.getName() + ".actor";

    private final SessionService sessions;

    public JublawomaAdminAuthorization(SessionService sessions) {
        this.sessions = sessions;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        var actor = sessions.validate(bearerToken(request.getHeader(HttpHeaders.AUTHORIZATION)));
        if (actor.permissions() != null
                && (actor.permissions().contains(ADMIN_PERMISSION) || actor.permissions().contains(SITE_PERMISSION))) {
            request.setAttribute(ACTOR_ATTRIBUTE, actor);
            return true;
        }
        throw new ApiException(HttpStatus.FORBIDDEN, "auth.forbidden", "Insufficient permissions");
    }

    static ActorResponse requireActor(HttpServletRequest request) {
        var actor = request.getAttribute(ACTOR_ATTRIBUTE);
        if (actor instanceof ActorResponse response) {
            return response;
        }
        throw new IllegalStateException("Jublawoma admin actor is missing");
    }

    private static String bearerToken(String authorization) {
        if (authorization == null || !authorization.startsWith(BEARER_PREFIX)) {
            return null;
        }
        return authorization.substring(BEARER_PREFIX.length()).trim();
    }
}
