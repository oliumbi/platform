package ch.oliumbi.platform.zelglihof.reservations;

import ch.oliumbi.platform.shared.studio.StudioSupport;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Locale;
import java.util.UUID;

public record ReservationRequest(
        @NotNull UUID submissionId,
        @NotNull UUID productId,
        @NotNull UUID variantId,
        @NotBlank @Size(min = 2, max = 120) String name,

        @Size(max = 320) @Pattern(regexp = "^$|^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
        String email,

        @NotBlank @Size(min = 3, max = 40) String phone,
        @NotNull @Min(1) @Max(100) Integer quantity,
        @Size(max = 3000) String note,
        @Size(max = 3000) String website) {

    public ReservationRequest {
        if (email == null) {
            throw new IllegalArgumentException("Email is required");
        }
        if (!email.isEmpty()) {
            email = normalizeEmail(email);
        }
        if (note == null) {
            throw new IllegalArgumentException("Note is required");
        }
        name = trim(name);
        phone = trim(phone);
        note = note.trim();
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
