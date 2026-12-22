package ch.oliumbi.platform.unclet.reviews;

import ch.oliumbi.platform.unclet.admin.UncletAdminSupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class ReviewModels {

    private ReviewModels() {
    }

    public record ReviewInput(
            @NotNull @Min(1) @Max(5) Integer stars,
            @NotBlank @Size(max = 240) String name,
            @NotBlank @Size(max = 100000) String description,
            @NotNull Boolean visible) {

        public ReviewInput {
            name = UncletAdminSupport.trim(name);
            description = UncletAdminSupport.trim(description);
        }
    }

    public record ReviewUpdate(
            @NotNull @Valid ReviewInput values,
            @NotBlank @Size(max = 64) String updatedAt) {

        public ReviewUpdate {
            updatedAt = UncletAdminSupport.trim(updatedAt);
        }
    }

    public record ReviewResponse(
            String id,
            int stars,
            String name,
            String description,
            boolean visible,
            String createdAt,
            String updatedAt) {
    }
}
