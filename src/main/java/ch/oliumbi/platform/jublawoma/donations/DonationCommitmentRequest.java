package ch.oliumbi.platform.jublawoma.donations;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record DonationCommitmentRequest(
        @NotNull UUID submissionId,
        UUID donationId,
        @NotNull UUID itemId,
        @NotBlank @Size(min = 2, max = 120) String name,
        @NotBlank @Size(min = 3, max = 40) String phone,

        @NotNull @Schema(minLength = 0, maxLength = 120) @Pattern(regexp = "^(?!0+(?:\\.0*)?$)\\d+(?:\\.\\d+)?$")
        String quantity,

        @Size(max = 3000) String note,
        @Size(max = 3000) String website) {

    public DonationCommitmentRequest {
        name = trim(name);
        phone = trim(phone);
        quantity = trim(quantity);
        note = note == null ? "" : note.trim();
        if (donationId == null || quantity == null || quantity.isEmpty()) {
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
