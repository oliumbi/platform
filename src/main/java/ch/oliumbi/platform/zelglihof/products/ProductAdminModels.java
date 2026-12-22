package ch.oliumbi.platform.zelglihof.products;

import ch.oliumbi.platform.zelglihof.admin.ZelglihofAdminSupport;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class ProductAdminModels {

    private ProductAdminModels() {
    }

    public record ProductInput(
            @NotBlank @Size(max = 240) String name,
            @NotBlank @Size(max = 100000) String description,
            @NotBlank @Size(max = 100000) String body,
            @Size(max = 64) String imageId,
            @NotNull Boolean visible,
            @NotNull Boolean reservable,
            @Size(max = 64) String startsAt,
            @Size(max = 64) String endsAt) {

        public ProductInput {
            name = ZelglihofAdminSupport.trim(name);
            description = ZelglihofAdminSupport.trim(description);
            body = ZelglihofAdminSupport.trim(body);
            imageId = ZelglihofAdminSupport.trim(imageId);
            startsAt = ZelglihofAdminSupport.trim(startsAt);
            endsAt = ZelglihofAdminSupport.trim(endsAt);
        }
    }

    public record ProductUpdate(
            @NotNull @Valid ProductInput values,
            @NotBlank @Size(max = 64) String updatedAt) {

        public ProductUpdate {
            updatedAt = ZelglihofAdminSupport.trim(updatedAt);
        }
    }

    @Schema(name = "ZelglihofAdminProductResponse")
    public record ProductResponse(
            String id,
            String name,
            String description,
            String body,
            String imageId,
            boolean visible,
            boolean reservable,
            String startsAt,
            String endsAt,
            String archivedAt,
            String archivedBy,
            String createdAt,
            String updatedAt) {
    }
}
