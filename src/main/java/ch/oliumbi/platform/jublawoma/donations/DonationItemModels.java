package ch.oliumbi.platform.jublawoma.donations;

import ch.oliumbi.platform.shared.studio.StudioSupport;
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
            donationId = StudioSupport.trim(donationId);
            name = StudioSupport.trim(name);
            detail = StudioSupport.trim(detail);
            quantity = StudioSupport.trim(quantity);
            step = StudioSupport.trim(step);
            unit = StudioSupport.trim(unit);
        }
    }

    public record DonationItemUpdate(
            @NotNull @Valid DonationItemInput values,
            @NotBlank @Size(max = 64) String updatedAt) {

        public DonationItemUpdate {
            updatedAt = StudioSupport.trim(updatedAt);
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
