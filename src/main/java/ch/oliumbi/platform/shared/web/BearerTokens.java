package ch.oliumbi.platform.shared.web;

import java.util.Locale;

/** Extract an RFC 6750 bearer token, matching the scheme case-insensitively. */
public final class BearerTokens {

    private BearerTokens() {}

    public static String token(String authorization) {
        if (authorization == null) {
            return null;
        }
        var space = authorization.indexOf(' ');
        if (space <= 0) {
            return null;
        }
        var scheme = authorization.substring(0, space);
        if (!"bearer".equals(scheme.toLowerCase(Locale.ROOT))) {
            return null;
        }
        return authorization.substring(space + 1).trim();
    }
}
