package ch.oliumbi.platform.identity.api;

import ch.oliumbi.platform.identity.security.ValidPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AccountCreateRequest(
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Email @Size(max = 320) String email,
        @NotBlank @ValidPassword String password) {

    public AccountCreateRequest {
        name = name == null ? null : name.trim();
        email = email == null ? null : email.trim();
    }
}
