package ch.oliumbi.platform.jublawoma.donations;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "JublawomaDonationCommitmentOutcome")
public record DonationCommitmentResponse(String outcome, String reference) {

    public static DonationCommitmentResponse committed(String reference) {
        return new DonationCommitmentResponse("committed", reference);
    }

    public static DonationCommitmentResponse outcome(String outcome) {
        return new DonationCommitmentResponse(outcome, null);
    }
}
