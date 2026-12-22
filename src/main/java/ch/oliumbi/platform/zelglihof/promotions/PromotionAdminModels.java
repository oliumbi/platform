package ch.oliumbi.platform.zelglihof.promotions;

import ch.oliumbi.platform.zelglihof.admin.ZelglihofAdminSupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class PromotionAdminModels {

    private PromotionAdminModels() {
    }

    public record PromotionInput(
            @NotBlank @Size(max = 240) String title,
            @NotBlank @Size(max = 100000) String description,
            @NotBlank @Size(max = 2048) String link,
            @Size(max = 64) String imageId,
            @NotBlank @Size(max = 64) String startsAt,
            @NotBlank @Size(max = 64) String endsAt) {

        public PromotionInput {
            title = ZelglihofAdminSupport.trim(title);
            description = ZelglihofAdminSupport.trim(description);
            link = ZelglihofAdminSupport.trim(link);
            imageId = ZelglihofAdminSupport.trim(imageId);
            startsAt = ZelglihofAdminSupport.trim(startsAt);
            endsAt = ZelglihofAdminSupport.trim(endsAt);
        }
    }

    public record PromotionUpdate(
            @NotNull @Valid PromotionInput values,
            @NotBlank @Size(max = 64) String updatedAt) {

        public PromotionUpdate {
            updatedAt = ZelglihofAdminSupport.trim(updatedAt);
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
