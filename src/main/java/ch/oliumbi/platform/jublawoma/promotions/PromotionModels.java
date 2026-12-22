package ch.oliumbi.platform.jublawoma.promotions;

import ch.oliumbi.platform.jublawoma.admin.JublawomaAdminSupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class PromotionModels {

    private PromotionModels() {
    }

    public record PromotionInput(
            @NotBlank @Size(max = 240) String title,
            @NotBlank @Size(max = 100000) String description,
            @NotBlank @Size(max = 2048) String link,
            @Size(max = 64) String imageId,
            @NotBlank @Size(max = 64) String startsAt,
            @NotBlank @Size(max = 64) String endsAt) {

        public PromotionInput {
            title = JublawomaAdminSupport.trim(title);
            description = JublawomaAdminSupport.trim(description);
            link = JublawomaAdminSupport.trim(link);
            imageId = JublawomaAdminSupport.trim(imageId);
            startsAt = JublawomaAdminSupport.trim(startsAt);
            endsAt = JublawomaAdminSupport.trim(endsAt);
        }
    }

    public record PromotionUpdate(
            @NotNull @Valid PromotionInput values,
            @NotBlank @Size(max = 64) String updatedAt) {

        public PromotionUpdate {
            updatedAt = JublawomaAdminSupport.trim(updatedAt);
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
