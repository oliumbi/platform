package ch.oliumbi.platform.jublawoma.donations;

import io.swagger.v3.oas.annotations.media.Schema;

public final class DonationCommitmentModels {

    private DonationCommitmentModels() {
    }

    @Schema(name = "JublawomaStudioDonationCommitmentResponse")
    public record DonationCommitmentResponse(
            String id,
            String donationId,
            String donationItemId,
            String donationTitle,
            String itemName,
            String itemDetail,
            String itemQuantity,
            String step,
            String unit,
            String name,
            String phone,
            String quantity,
            String note,
            String submissionId,
            String createdAt,
            String updatedAt) {
    }
}
