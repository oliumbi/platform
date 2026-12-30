package ch.oliumbi.platform.unclet.reviews;

import com.fasterxml.jackson.annotation.JsonAnySetter;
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

    public ReviewSubmissionRequest {
        name = trim(name);
        description = trim(description);
        if (name == null || name.length() < 2) {
            throw new IllegalArgumentException("Request failed validation");
        }
    }

    @JsonAnySetter
    public void rejectUnknown(String name, Object value) {
        throw new IllegalArgumentException("Unknown field: " + name);
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
