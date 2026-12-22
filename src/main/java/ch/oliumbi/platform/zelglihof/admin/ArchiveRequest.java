package ch.oliumbi.platform.zelglihof.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ArchiveRequest(
        @NotBlank @Size(max = 64) String updatedAt) {

    public ArchiveRequest {
        updatedAt = updatedAt == null ? null : updatedAt.trim();
    }
}
