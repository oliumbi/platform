package ch.oliumbi.platform.zelglihof.newsletter.campaign;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CampaignUpdateRequest(
        @NotBlank @Size(max = 240) String subject,
        @NotBlank @Size(max = 100000) String body,
        @NotBlank String updatedAt) {

    public CampaignUpdateRequest {
        subject = subject == null ? null : subject.trim();
        body = body == null ? null : body.trim();
        updatedAt = updatedAt == null ? null : updatedAt.trim();
    }
}
