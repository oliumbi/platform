package ch.oliumbi.platform.unclet.inquiries;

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

public record InquirySubmissionRequest(
        @NotNull UUID submissionId,
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 320) String email,
        @NotBlank @Size(max = 40) String phone,
        @Pattern(regexp = "^$|^\\d{4}-\\d{2}-\\d{2}$") String date,
        @Size(max = 3000) String location,
        @NotNull @Min(1) @Max(10000) Integer guests,
        @Size(max = 3000) String note,
        @Size(max = 3000) String website) {

    public InquirySubmissionRequest {
        name = trim(name);
        email = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
        phone = trim(phone);
        location = trim(location);
        note = trim(note);
        if (name == null
                || name.length() < 2
                || email == null
                || email.isEmpty()
                || !java.util.regex.Pattern.matches(StudioSupport.EMAIL_PATTERN, email)
                || phone == null
                || phone.length() < 3
                || date == null
                || location == null
                || note == null) {
            throw new IllegalArgumentException("Request failed validation");
        }
    }

    @JsonAnySetter
    public void rejectUnknown(String name, Object value) {
        throw new IllegalArgumentException("Unknown field: " + name);
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
