package ch.oliumbi.platform.jublawoma.api;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record DonationCommitmentResponse(String outcome, String reference) {

    public static DonationCommitmentResponse committed(String reference) {
        return new DonationCommitmentResponse("committed", reference);
    }

    public static DonationCommitmentResponse outcome(String outcome) {
        return new DonationCommitmentResponse(outcome, null);
    }
}
