package ch.oliumbi.platform.assets.web;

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
public class AdminAssetsAuthorization implements HandlerInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String STUDIO_ADMIN = "studio.admin";
    private static final String ACTOR_ATTRIBUTE = AdminAssetsAuthorization.class.getName() + ".actor";

    private final SessionService sessions;

    public AdminAssetsAuthorization(SessionService sessions) {
        this.sessions = sessions;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        var actor = sessions.validate(bearerToken(request.getHeader(HttpHeaders.AUTHORIZATION)));
        if (allow(request, actor)) {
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
        throw new IllegalStateException("Admin assets actor is missing");
    }

    private static boolean allow(HttpServletRequest request, ActorResponse actor) {
        var permissions = actor.permissions() == null ? java.util.List.<String>of() : actor.permissions();
        if (permissions.contains(STUDIO_ADMIN)) {
            return true;
        }
        var site = request.getParameter("site");
        return site != null && !site.isBlank() && permissions.contains(site.trim() + ".manage");
    }

    static String bearerToken(String authorization) {
        if (authorization == null || !authorization.startsWith(BEARER_PREFIX)) {
            return null;
        }
        return authorization.substring(BEARER_PREFIX.length()).trim();
    }
}
