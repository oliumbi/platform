package ch.oliumbi.platform.unclet.reviews;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record ReviewSubmissionRequest(
        @NotNull UUID submissionId,
        @NotNull @Min(1) @Max(5) Integer stars,
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(min = 5, max = 3000) String description,
        @Size(max = 3000) String website) {
}
