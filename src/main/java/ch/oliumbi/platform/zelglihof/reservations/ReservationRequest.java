package ch.oliumbi.platform.zelglihof.reservations;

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
        @Size(max = 320)
        @Pattern(regexp = "^$|^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
        String email,
        @NotBlank @Size(min = 3, max = 40) String phone,
        @NotNull @Min(1) @Max(100) Integer quantity,
        @Size(max = 3000) String note,
        @Size(max = 3000) String website) {

    public ReservationRequest {
        name = trim(name);
        email = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
        phone = trim(phone);
        note = note == null ? "" : note.trim();
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
