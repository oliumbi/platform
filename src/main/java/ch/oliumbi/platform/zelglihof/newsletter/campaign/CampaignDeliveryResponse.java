package ch.oliumbi.platform.zelglihof.newsletter.campaign;

import java.util.List;

public record CampaignDeliveryResponse(
        long recipientCount,
        long sent,
        long failed,
        long pending,
        List<FailedMessageResponse> failedMessages,
        boolean canViewMessages) {
}
