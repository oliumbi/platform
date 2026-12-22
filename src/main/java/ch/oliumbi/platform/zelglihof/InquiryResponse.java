package ch.oliumbi.platform.zelglihof;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "ZelglihofInquirySubmissionResponse")
public record InquiryResponse(String outcome, String reference) {
}
