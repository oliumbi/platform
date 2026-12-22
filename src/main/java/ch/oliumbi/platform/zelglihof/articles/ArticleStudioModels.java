package ch.oliumbi.platform.zelglihof.articles;

import ch.oliumbi.platform.shared.studio.StudioSupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class ArticleStudioModels {

    private ArticleStudioModels() {
    }

    public record ArticleInput(
            @NotBlank @Size(max = 120)
            @Pattern(regexp = "^[a-z0-9]+(?:-[a-z0-9]+)*$") String slug,
            @NotBlank @Size(max = 240) String title,
            @NotBlank @Size(max = 100000) String description,
            @Size(max = 64) String imageId,
            @NotBlank @Size(max = 100000) String body,
            @NotNull Boolean published,
            @Pattern(regexp = "^\\d{4}-\\d{2}-\\d{2}$") String publishedOn) {

        public ArticleInput {
            slug = StudioSupport.trim(slug);
            title = StudioSupport.trim(title);
            description = StudioSupport.trim(description);
            imageId = StudioSupport.trim(imageId);
            body = StudioSupport.trim(body);
            publishedOn = StudioSupport.trim(publishedOn);
        }
    }

    public record ArticleUpdate(
            @NotNull @Valid ArticleInput values,
            @NotBlank @Size(max = 64) String updatedAt) {

        public ArticleUpdate {
            updatedAt = StudioSupport.trim(updatedAt);
        }
    }

    public record ArticleResponse(
            String id,
            String slug,
            String title,
            String description,
            String imageId,
            String body,
            boolean published,
            String publishedOn,
            String createdAt,
            String updatedAt) {
    }
}
