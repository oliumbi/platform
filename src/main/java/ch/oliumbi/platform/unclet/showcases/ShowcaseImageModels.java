package ch.oliumbi.platform.unclet.showcases;

import ch.oliumbi.platform.unclet.admin.UncletAdminSupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class ShowcaseImageModels {

    private ShowcaseImageModels() {
    }

    public record ShowcaseImageInput(
            @NotBlank @Size(max = 64) String showcaseId,
            @NotBlank @Size(max = 64) String imageId,
            @NotBlank @Size(max = 240) String description) {

        public ShowcaseImageInput {
            showcaseId = UncletAdminSupport.trim(showcaseId);
            imageId = UncletAdminSupport.trim(imageId);
            description = UncletAdminSupport.trim(description);
        }
    }

    public record ShowcaseImageUpdate(
            @NotNull @Valid ShowcaseImageInput values,
            @NotBlank @Size(max = 64) String updatedAt) {

        public ShowcaseImageUpdate {
            updatedAt = UncletAdminSupport.trim(updatedAt);
        }
    }

    public record ShowcaseImageResponse(
            String showcaseId,
            String imageId,
            String description,
            String createdAt,
            String updatedAt) {
    }
}
