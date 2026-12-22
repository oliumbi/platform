package ch.oliumbi.platform.unclet.inquiries;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record InquirySubmissionRequest(
        @NotNull UUID submissionId,
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 320) String email,
        @NotBlank @Size(max = 40) String phone,
        @Pattern(regexp = "^$|^\\d{4}-\\d{2}-\\d{2}$") String date,
        @Size(max = 3000) String location,
        @NotNull @Min(1) @Max(10000) Integer guests,
        @Size(max = 3000) String note,
        @Size(max = 3000) String website) {
}
