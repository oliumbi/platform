package ch.oliumbi.platform.zelglihof.newsletter.campaign;

import java.time.Instant;
import java.util.UUID;

public record CampaignResponse(
        UUID id,
        String subject,
        String body,
        String status,
        int recipientCount,
        Instant createdAt,
        Instant updatedAt) {

    public static CampaignResponse from(CampaignRepository.CampaignRow row) {
        return new CampaignResponse(
                row.id(),
                row.subject(),
                row.body(),
                row.status(),
                row.recipientCount(),
                row.createdAt(),
                row.updatedAt());
    }
}
