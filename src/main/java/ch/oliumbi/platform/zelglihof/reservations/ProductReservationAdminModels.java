package ch.oliumbi.platform.zelglihof.reservations;

import ch.oliumbi.platform.zelglihof.admin.ZelglihofAdminSupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class ProductReservationAdminModels {

    private ProductReservationAdminModels() {
    }

    public record ReservationStatusInput(
            @NotBlank
            @Pattern(regexp = "^(new|in-progress|completed|cancelled)$") String status) {

        public ReservationStatusInput {
            status = ZelglihofAdminSupport.trim(status);
        }
    }

    public record ReservationUpdate(
            @NotNull @Valid ReservationStatusInput values,
            @NotBlank @Size(max = 64) String updatedAt) {

        public ReservationUpdate {
            updatedAt = ZelglihofAdminSupport.trim(updatedAt);
        }
    }

    public record ReservationCancelRequest(
            @NotBlank @Size(max = 64) String updatedAt,
            @Size(max = 500) String reason) {

        public ReservationCancelRequest {
            updatedAt = ZelglihofAdminSupport.trim(updatedAt);
            reason = ZelglihofAdminSupport.trim(reason);
        }
    }

    public record ProductReservationResponse(
            String id,
            String productId,
            String productVariantId,
            String productName,
            String variantName,
            String variantDescription,
            Integer variantQuantity,
            String variantPrice,
            String name,
            String phone,
            String email,
            Integer quantity,
            String note,
            String status,
            String cancelledAt,
            String cancelledBy,
            String cancellationReason,
            boolean stockRestored,
            String submissionId,
            String createdAt,
            String updatedAt) {
    }
}
