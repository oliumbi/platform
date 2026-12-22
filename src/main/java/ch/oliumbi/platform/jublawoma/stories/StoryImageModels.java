package ch.oliumbi.platform.jublawoma.stories;

import ch.oliumbi.platform.jublawoma.admin.JublawomaAdminSupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class StoryImageModels {

    private StoryImageModels() {
    }

    public record StoryImageInput(
            @NotBlank @Size(max = 64) String storyId,
            @NotBlank @Size(max = 64) String imageId,
            @NotBlank @Size(max = 240) String description) {

        public StoryImageInput {
            storyId = JublawomaAdminSupport.trim(storyId);
            imageId = JublawomaAdminSupport.trim(imageId);
            description = JublawomaAdminSupport.trim(description);
        }
    }

    public record StoryImageUpdate(
            @NotNull @Valid StoryImageInput values,
            @NotBlank @Size(max = 64) String updatedAt) {

        public StoryImageUpdate {
            updatedAt = JublawomaAdminSupport.trim(updatedAt);
        }
    }

    public record StoryImageResponse(
            String storyId,
            String imageId,
            String description,
            String createdAt,
            String updatedAt) {
    }
}
