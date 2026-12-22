package ch.oliumbi.platform.zelglihof.newsletter.subscriber;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubscriptionRequest(
        @NotBlank @Size(max = 320) @Email String email,
        @Size(max = 3000) String website) {

    public SubscriptionRequest {
        email = email == null ? null : email.trim();
        website = website == null ? null : website.trim();
    }
}
