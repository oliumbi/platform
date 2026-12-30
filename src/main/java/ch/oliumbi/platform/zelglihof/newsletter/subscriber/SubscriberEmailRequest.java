package ch.oliumbi.platform.zelglihof.newsletter.subscriber;

import ch.oliumbi.platform.shared.studio.StudioSupport;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;

public record SubscriberEmailRequest(
        @NotBlank @Size(max = 320) @Email String email) {

    public SubscriberEmailRequest {
        email = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
        if (email != null && !email.isEmpty() && !java.util.regex.Pattern.matches(StudioSupport.EMAIL_PATTERN, email)) {
            throw new IllegalArgumentException("Invalid email");
        }
    }
}
