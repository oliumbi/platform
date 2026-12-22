package ch.oliumbi.platform.identity.api;

import ch.oliumbi.platform.identity.security.ValidPassword;
import jakarta.validation.constraints.NotBlank;

public record AccountPasswordRequest(
        @NotBlank @ValidPassword String password) {
}
