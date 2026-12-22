package ch.oliumbi.platform.unclet.showcases;

import ch.oliumbi.platform.shared.studio.StudioSupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class ShowcaseStudioModels {

    private ShowcaseStudioModels() {
    }

    public record ShowcaseInput(
            @NotBlank @Size(max = 120)
            @Pattern(regexp = "^[a-z0-9]+(?:-[a-z0-9]+)*$") String slug,
            @NotBlank @Size(max = 240) String title,
            @NotBlank @Size(max = 240) String location,
            @NotNull @Min(0) Integer guestCount,
            @Size(max = 64) String imageId,
            @NotNull Boolean published,
            @Pattern(regexp = "^\\d{4}-\\d{2}-\\d{2}$") String publishedOn,
            @Size(max = 100000) String body) {

        public ShowcaseInput {
            title = StudioSupport.trim(title);
            location = StudioSupport.trim(location);
            imageId = StudioSupport.trim(imageId);
            publishedOn = StudioSupport.trim(publishedOn);
            body = StudioSupport.trim(body);
        }
    }

    public record ShowcaseUpdate(
            @NotNull @Valid ShowcaseInput values,
            @NotBlank @Size(max = 64) String updatedAt) {

        public ShowcaseUpdate {
            updatedAt = StudioSupport.trim(updatedAt);
        }
    }

    public record ShowcaseResponse(
            String id,
            String slug,
            String title,
            String location,
            int guestCount,
            String imageId,
            boolean published,
            String publishedOn,
            String body,
            String createdAt,
            String updatedAt) {
    }
}
