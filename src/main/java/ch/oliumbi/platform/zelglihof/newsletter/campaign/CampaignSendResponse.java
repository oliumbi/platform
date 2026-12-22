package ch.oliumbi.platform.zelglihof.newsletter.campaign;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CampaignSendResponse(String outcome, Integer count, String savedAt, Integer limit) {

    public static CampaignSendResponse queued(int count, String savedAt) {
        return new CampaignSendResponse("queued", count, savedAt, null);
    }

    public static CampaignSendResponse staleDraft() {
        return new CampaignSendResponse("stale-draft", null, null, null);
    }

    public static CampaignSendResponse tooLarge(int count, int limit) {
        return new CampaignSendResponse("too-large", count, null, limit);
    }
}
