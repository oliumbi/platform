package ch.oliumbi.platform.jublawoma.stories;

import ch.oliumbi.platform.shared.studio.StudioSupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class StoryModels {

    private StoryModels() {
    }

    public record StoryInput(
            @NotBlank @Size(max = 120)
            @Pattern(regexp = "^[a-z0-9]+(?:-[a-z0-9]+)*$") String slug,
            @NotBlank @Size(max = 240) String title,
            @NotBlank @Size(max = 100000) String description,
            @NotBlank @Size(max = 240) String author,
            @Size(max = 64) String imageId,
            @NotBlank @Size(max = 100000) String body,
            @NotNull Boolean published,
            @Pattern(regexp = "^\\d{4}-\\d{2}-\\d{2}$") String publishedOn) {

        public StoryInput {
            title = StudioSupport.trim(title);
            description = StudioSupport.trim(description);
            author = StudioSupport.trim(author);
            imageId = StudioSupport.trim(imageId);
            body = StudioSupport.trim(body);
            publishedOn = StudioSupport.trim(publishedOn);
        }
    }

    public record StoryUpdate(
            @NotNull @Valid StoryInput values,
            @NotBlank @Size(max = 64) String updatedAt) {

        public StoryUpdate {
            updatedAt = StudioSupport.trim(updatedAt);
        }
    }

    public record StoryResponse(
            String id,
            String slug,
            String title,
            String description,
            String author,
            String imageId,
            String body,
            boolean published,
            String publishedOn,
            String createdAt,
            String updatedAt) {
    }
}
