package ch.oliumbi.platform.zelglihof.inquiries;

import ch.oliumbi.platform.zelglihof.admin.ZelglihofAdminSupport;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class InquiryAdminModels {

    private InquiryAdminModels() {
    }

    public record InquiryInput(
            @NotBlank
            @Pattern(regexp = "^(new|in-progress|completed|cancelled)$") String status) {

        public InquiryInput {
            status = ZelglihofAdminSupport.trim(status);
        }
    }

    public record InquiryUpdate(
            @NotNull @Valid InquiryInput values,
            @NotBlank @Size(max = 64) String updatedAt) {

        public InquiryUpdate {
            updatedAt = ZelglihofAdminSupport.trim(updatedAt);
        }
    }

    @Schema(name = "ZelglihofAdminInquiryResponse")
    public record InquiryResponse(
            String id,
            String status,
            String subject,
            String name,
            String phone,
            String email,
            String message,
            String submissionId,
            String createdAt,
            String updatedAt) {
    }
}
