package ch.oliumbi.platform.zelglihof.newsletter.campaign;

import jakarta.validation.constraints.NotBlank;

public record CampaignSendRequest(@NotBlank String updatedAt) {

    public CampaignSendRequest {
        updatedAt = updatedAt == null ? null : updatedAt.trim();
    }
}
