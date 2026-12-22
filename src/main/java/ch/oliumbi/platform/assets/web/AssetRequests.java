package ch.oliumbi.platform.assets.web;

import ch.oliumbi.platform.shared.web.ApiException;
import org.springframework.http.HttpStatus;

final class AssetRequests {
    private static final int SITE_MAX_LENGTH = 100;
    private static final int SEARCH_MAX_LENGTH = 240;

    private AssetRequests() {
    }

    static String requireSite(String site) {
        if (site == null || site.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", "Site is required");
        }
        var trimmed = site.trim();
        if (trimmed.length() > SITE_MAX_LENGTH) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", "Site is too long");
        }
        return trimmed;
    }

    static String optionalSearch(String search) {
        if (search == null) {
            return null;
        }
        if (search.length() > SEARCH_MAX_LENGTH) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", "Search is too long");
        }
        return search;
    }
}
