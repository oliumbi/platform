package ch.oliumbi.platform.jublawoma.donations;

import ch.oliumbi.platform.shared.studio.StudioSupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class DonationModels {

    private DonationModels() {
    }

    public record DonationInput(
            @NotBlank @Size(max = 240) String title,
            @NotBlank @Size(max = 100000) String description,
            @NotBlank @Size(max = 240) String contact,
            @NotBlank @Size(max = 64) String startsAt,
            @NotBlank @Size(max = 64) String endsAt) {

        public DonationInput {
            title = StudioSupport.trim(title);
            description = StudioSupport.trim(description);
            contact = StudioSupport.trim(contact);
            startsAt = StudioSupport.trim(startsAt);
            endsAt = StudioSupport.trim(endsAt);
        }
    }

    public record DonationUpdate(
            @NotNull @Valid DonationInput values,
            @NotBlank @Size(max = 64) String updatedAt) {

        public DonationUpdate {
            updatedAt = StudioSupport.trim(updatedAt);
        }
    }

    public record DonationResponse(
            String id,
            String title,
            String description,
            String contact,
            String startsAt,
            String endsAt,
            String createdAt,
            String updatedAt) {
    }
}
