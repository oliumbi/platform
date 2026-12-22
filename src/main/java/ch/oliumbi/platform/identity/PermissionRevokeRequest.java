package ch.oliumbi.platform.identity;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PermissionRevokeRequest(
        @NotBlank @Size(max = 255) String permission) {
}
