package ch.oliumbi.platform.jublawoma.donations;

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
        @NotBlank
        @Size(max = 120)
        @Pattern(regexp = "^(?!0+(?:\\.0*)?$)\\d+(?:\\.\\d+)?$")
        String quantity,
        @Size(max = 3000) String note,
        @Size(max = 3000) String website) {

    public DonationCommitmentRequest {
        name = trim(name);
        phone = trim(phone);
        quantity = trim(quantity);
        note = note == null ? "" : note.trim();
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
