package ch.oliumbi.platform.unclet.inquiries;

import ch.oliumbi.platform.shared.studio.StudioSupport;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class InquiryStudioModels {

    private InquiryStudioModels() {
    }

    public record InquiryInput(
            @NotBlank
            @Pattern(regexp = "^(new|in-progress|completed|cancelled)$") String status) {

        public InquiryInput {
            status = StudioSupport.trim(status);
        }
    }

    public record InquiryUpdate(
            @NotNull @Valid InquiryInput values,
            @NotBlank @Size(max = 64) String updatedAt) {

        public InquiryUpdate {
            updatedAt = StudioSupport.trim(updatedAt);
        }
    }

    @Schema(name = "UncletStudioInquiryResponse")
    public record InquiryResponse(
            String id,
            String status,
            String name,
            String email,
            String phone,
            String eventOn,
            String location,
            Integer guestCount,
            String note,
            String submissionId,
            String createdAt,
            String updatedAt) {
    }
}
