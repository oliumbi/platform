package ch.oliumbi.platform.zelglihof.newsletter.subscriber;

import ch.oliumbi.platform.shared.studio.StudioSupport;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;

public record SubscriptionRequest(
        @NotBlank @Size(max = 320) @Email String email,
        @Size(max = 3000) String website) {

    public SubscriptionRequest {
        email = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
        if (email != null && !email.isEmpty() && !java.util.regex.Pattern.matches(StudioSupport.EMAIL_PATTERN, email)) {
            throw new IllegalArgumentException("Invalid email");
        }
    }

    @JsonAnySetter
    public void rejectUnknown(String name, Object value) {
        throw new IllegalArgumentException("Unknown field: " + name);
    }
}
