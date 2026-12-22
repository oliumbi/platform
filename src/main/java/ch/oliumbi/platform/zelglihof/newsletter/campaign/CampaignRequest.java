package ch.oliumbi.platform.zelglihof.newsletter.campaign;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CampaignRequest(
        @NotBlank @Size(max = 240) String subject,
        @NotBlank @Size(max = 100000) String body) {

    public CampaignRequest {
        subject = subject == null ? null : subject.trim();
        body = body == null ? null : body.trim();
    }
}
