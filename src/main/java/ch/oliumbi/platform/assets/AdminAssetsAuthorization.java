package ch.oliumbi.platform.assets;

import ch.oliumbi.platform.identity.SessionService;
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

    private final SessionService sessions;

    public AdminAssetsAuthorization(SessionService sessions) {
        this.sessions = sessions;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        var actor = sessions.validate(bearerToken(request.getHeader(HttpHeaders.AUTHORIZATION)));
        if (actor.permissions().contains(STUDIO_ADMIN)) {
            return true;
        }
        var site = request.getParameter("site");
        if (site != null && !site.isBlank() && actor.permissions().contains(site.trim() + ".manage")) {
            return true;
        }
        throw new ApiException(HttpStatus.FORBIDDEN, "auth.forbidden", "Insufficient permissions");
    }

    static String bearerToken(String authorization) {
        if (authorization == null || !authorization.startsWith(BEARER_PREFIX)) {
            return null;
        }
        return authorization.substring(BEARER_PREFIX.length()).trim();
    }
}
