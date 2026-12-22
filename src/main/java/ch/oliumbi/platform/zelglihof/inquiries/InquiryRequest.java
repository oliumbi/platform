package ch.oliumbi.platform.zelglihof.inquiries;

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
        name = trim(name);
        email = email == null || email.isBlank() ? null : email.trim().toLowerCase(Locale.ROOT);
        phone = trim(phone);
        subject = subject == null ? null : subject.trim().toLowerCase(Locale.ROOT);
        message = trim(message);
        website = website == null ? null : website.trim();
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
