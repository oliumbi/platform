package ch.oliumbi.platform.zelglihof.products;

import ch.oliumbi.platform.zelglihof.admin.ZelglihofAdminSupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class ProductVariantAdminModels {

    private ProductVariantAdminModels() {
    }

    public record ProductVariantInput(
            @NotBlank @Size(max = 64) String productId,
            @NotBlank @Size(max = 240) String name,
            @Size(max = 100000) String description,
            @Size(max = 64) String imageId,
            @NotBlank @Size(max = 240) String price,
            @Min(0) Integer quantity) {

        public ProductVariantInput {
            productId = ZelglihofAdminSupport.trim(productId);
            name = ZelglihofAdminSupport.trim(name);
            description = ZelglihofAdminSupport.trim(description);
            imageId = ZelglihofAdminSupport.trim(imageId);
            price = ZelglihofAdminSupport.trim(price);
        }
    }

    public record ProductVariantUpdate(
            @NotNull @Valid ProductVariantInput values,
            @NotBlank @Size(max = 64) String updatedAt) {

        public ProductVariantUpdate {
            updatedAt = ZelglihofAdminSupport.trim(updatedAt);
        }
    }

    public record ProductVariantResponse(
            String id,
            String productId,
            String name,
            String description,
            String imageId,
            String price,
            Integer quantity,
            String archivedAt,
            String archivedBy,
            String createdAt,
            String updatedAt) {
    }
}
