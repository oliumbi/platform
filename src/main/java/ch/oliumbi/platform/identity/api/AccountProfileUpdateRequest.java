package ch.oliumbi.platform.identity.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AccountProfileUpdateRequest(
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Email @Size(max = 320) String email) {

    public AccountProfileUpdateRequest {
        name = name == null ? null : name.trim();
        email = email == null ? null : email.trim();
    }
}
