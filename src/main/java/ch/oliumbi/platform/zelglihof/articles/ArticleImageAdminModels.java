package ch.oliumbi.platform.zelglihof.articles;

import ch.oliumbi.platform.zelglihof.admin.ZelglihofAdminSupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class ArticleImageAdminModels {

    private ArticleImageAdminModels() {
    }

    public record ArticleImageInput(
            @NotBlank @Size(max = 64) String articleId,
            @NotBlank @Size(max = 64) String imageId,
            @NotBlank @Size(max = 240) String description) {

        public ArticleImageInput {
            articleId = ZelglihofAdminSupport.trim(articleId);
            imageId = ZelglihofAdminSupport.trim(imageId);
            description = ZelglihofAdminSupport.trim(description);
        }
    }

    public record ArticleImageUpdate(
            @NotNull @Valid ArticleImageInput values,
            @NotBlank @Size(max = 64) String updatedAt) {

        public ArticleImageUpdate {
            updatedAt = ZelglihofAdminSupport.trim(updatedAt);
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
