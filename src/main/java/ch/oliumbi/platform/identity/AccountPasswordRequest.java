package ch.oliumbi.platform.identity;

import jakarta.validation.constraints.NotBlank;

public record AccountPasswordRequest(
        @NotBlank @ValidPassword String password) {
}
