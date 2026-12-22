package ch.oliumbi.platform.zelglihof.articles;

import ch.oliumbi.platform.shared.studio.StudioSupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class ArticleImageStudioModels {

    private ArticleImageStudioModels() {
    }

    public record ArticleImageInput(
            @NotBlank @Size(max = 64) String articleId,
            @NotBlank @Size(max = 64) String imageId,
            @NotBlank @Size(max = 240) String description) {

        public ArticleImageInput {
            articleId = StudioSupport.trim(articleId);
            imageId = StudioSupport.trim(imageId);
            description = StudioSupport.trim(description);
        }
    }

    public record ArticleImageUpdate(
            @NotNull @Valid ArticleImageInput values,
            @NotBlank @Size(max = 64) String updatedAt) {

        public ArticleImageUpdate {
            updatedAt = StudioSupport.trim(updatedAt);
        }
    }

    public record ArticleImageResponse(
            String articleId,
            String imageId,
            String description,
            String createdAt,
            String updatedAt) {
    }
}
