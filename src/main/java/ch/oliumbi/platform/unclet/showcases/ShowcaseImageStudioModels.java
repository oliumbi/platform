package ch.oliumbi.platform.unclet.showcases;

import ch.oliumbi.platform.shared.studio.StudioSupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class ShowcaseImageStudioModels {

    private ShowcaseImageStudioModels() {
    }

    public record ShowcaseImageInput(
            @NotBlank @Size(max = 64) String showcaseId,
            @NotBlank @Size(max = 64) String imageId,
            @NotBlank @Size(max = 240) String description) {

        public ShowcaseImageInput {
            showcaseId = StudioSupport.trim(showcaseId);
            imageId = StudioSupport.trim(imageId);
            description = StudioSupport.trim(description);
        }
    }

    public record ShowcaseImageUpdate(
            @NotNull @Valid ShowcaseImageInput values,
            @NotBlank @Size(max = 64) String updatedAt) {

        public ShowcaseImageUpdate {
            updatedAt = StudioSupport.trim(updatedAt);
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
