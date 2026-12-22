package ch.oliumbi.platform.identity.domain;

import ch.oliumbi.platform.shared.web.ApiException;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class IdentityInputNormalizer {

    public String normalizePermission(String permission) {
        if (permission == null || permission.isBlank()) {
            throw validation("Permission is required");
        }
        return permission.trim();
    }

    public String normalizeName(String name) {
        if (name == null || name.isBlank()) {
            throw validation("Name is required");
        }
        return name.trim().toLowerCase(Locale.ROOT);
    }

    public String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw validation("E-Mail is required");
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static ApiException validation(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", message);
    }
}
