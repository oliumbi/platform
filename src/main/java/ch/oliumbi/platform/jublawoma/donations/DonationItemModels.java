package ch.oliumbi.platform.jublawoma.donations;

import ch.oliumbi.platform.jublawoma.admin.JublawomaAdminSupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class DonationItemModels {

    private DonationItemModels() {
    }

    public record DonationItemInput(
            @NotBlank @Size(max = 64) String donationId,
            @NotBlank @Size(max = 240) String name,
            @Size(max = 240) String detail,
            @NotBlank @Size(max = 120)
            @Pattern(regexp = "^(?!0+(?:\\.0*)?$)\\d+(?:\\.\\d+)?$") String quantity,
            @NotBlank @Size(max = 120)
            @Pattern(regexp = "^(?!0+(?:\\.0*)?$)\\d+(?:\\.\\d+)?$") String step,
            @NotBlank @Size(max = 240) String unit) {

        public DonationItemInput {
            donationId = JublawomaAdminSupport.trim(donationId);
            name = JublawomaAdminSupport.trim(name);
            detail = JublawomaAdminSupport.trim(detail);
            quantity = JublawomaAdminSupport.trim(quantity);
            step = JublawomaAdminSupport.trim(step);
            unit = JublawomaAdminSupport.trim(unit);
        }
    }

    public record DonationItemUpdate(
            @NotNull @Valid DonationItemInput values,
            @NotBlank @Size(max = 64) String updatedAt) {

        public DonationItemUpdate {
            updatedAt = JublawomaAdminSupport.trim(updatedAt);
        }
    }

    public record DonationItemResponse(
            String id,
            String donationId,
            String name,
            String detail,
            String quantity,
            String step,
            String unit,
            String createdAt,
            String updatedAt) {
    }
}
