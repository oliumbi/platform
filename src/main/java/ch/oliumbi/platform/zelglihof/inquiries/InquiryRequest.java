package ch.oliumbi.platform.zelglihof.inquiries;

import ch.oliumbi.platform.shared.studio.StudioSupport;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Locale;
import java.util.UUID;

public record InquiryRequest(
        @NotNull UUID submissionId,
        @NotBlank @Size(min = 2, max = 120) String name,

        @Size(max = 320) @Pattern(regexp = "^$|^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
        String email,

        @NotBlank @Size(min = 3, max = 40) String phone,

        @NotNull @Pattern(regexp = "hofladen|reservation|hof|other")
        String subject,

        @NotBlank @Size(min = 10, max = 3000) String message,
        @Size(max = 3000) String website) {

    public InquiryRequest {
        if (email == null) {
            throw new IllegalArgumentException("Email is required");
        }
        if (!email.isEmpty()) {
            email = normalizeEmail(email);
        }
        name = trim(name);
        phone = trim(phone);
        message = trim(message);
    }

    private static String normalizeEmail(String value) {
        var normalized = value.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty() || !java.util.regex.Pattern.matches(StudioSupport.EMAIL_PATTERN, normalized)) {
            throw new IllegalArgumentException("Invalid email");
        }
        return normalized;
    }

    @JsonAnySetter
    public void rejectUnknown(String name, Object value) {
        throw new IllegalArgumentException("Unknown field: " + name);
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
