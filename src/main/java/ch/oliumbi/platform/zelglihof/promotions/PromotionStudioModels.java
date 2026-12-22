package ch.oliumbi.platform.zelglihof.promotions;

import ch.oliumbi.platform.shared.studio.StudioSupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class PromotionStudioModels {

    private PromotionStudioModels() {
    }

    public record PromotionInput(
            @NotBlank @Size(max = 240) String title,
            @NotBlank @Size(max = 100000) String description,
            @NotBlank @Size(max = 2048) String link,
            @Size(max = 64) String imageId,
            @NotBlank @Size(max = 64) String startsAt,
            @NotBlank @Size(max = 64) String endsAt) {

        public PromotionInput {
            title = StudioSupport.trim(title);
            description = StudioSupport.trim(description);
            link = StudioSupport.trim(link);
            imageId = StudioSupport.trim(imageId);
            startsAt = StudioSupport.trim(startsAt);
            endsAt = StudioSupport.trim(endsAt);
        }
    }

    public record PromotionUpdate(
            @NotNull @Valid PromotionInput values,
            @NotBlank @Size(max = 64) String updatedAt) {

        public PromotionUpdate {
            updatedAt = StudioSupport.trim(updatedAt);
        }
    }

    public record PromotionResponse(
            String id,
            String title,
            String description,
            String link,
            String imageId,
            String startsAt,
            String endsAt,
            String createdAt,
            String updatedAt) {
    }
}
