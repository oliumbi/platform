package ch.oliumbi.platform.zelglihof.reservations;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "product_reservation", schema = "zelglihof")
public class ProductReservationEntity {

    @Id
    private UUID id;

    @Column(name = "product_id")
    private UUID productId;

    @Column(name = "product_variant_id")
    private UUID productVariantId;

    @Column(name = "product_name", nullable = false)
    private String productName;

    @Column(name = "variant_name", nullable = false)
    private String variantName;

    @Column(name = "variant_description")
    private String variantDescription;

    @Column(name = "variant_quantity")
    private Integer variantQuantity;

    @Column(name = "variant_price", nullable = false)
    private String variantPrice;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String phone;

    private String email;

    @Column(nullable = false)
    private Integer quantity;

    private String note;

    @Column(nullable = false)
    private String status;

    @Column(name = "cancelled_at")
    private OffsetDateTime cancelledAt;

    @Column(name = "cancelled_by")
    private String cancelledBy;

    @Column(name = "cancellation_reason")
    private String cancellationReason;

    @Column(name = "stock_restored", nullable = false)
    private boolean stockRestored;

    @Column(name = "submission_id")
    private UUID submissionId;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected ProductReservationEntity() {
    }

    public void updateStatus(String status, OffsetDateTime updatedAt) {
        this.status = status;
        this.updatedAt = updatedAt;
    }

    public void cancel(String actor,
                       String reason,
                       boolean restoredStock,
                       OffsetDateTime timestamp) {
        this.status = "cancelled";
        this.cancelledAt = timestamp;
        this.cancelledBy = actor;
        this.cancellationReason = reason;
        this.stockRestored = restoredStock;
        this.updatedAt = timestamp;
    }

    public UUID getId() {
        return id;
    }

    public UUID getProductId() {
        return productId;
    }

    public UUID getProductVariantId() {
        return productVariantId;
    }

    public String getProductName() {
        return productName;
    }

    public String getVariantName() {
        return variantName;
    }

    public String getVariantDescription() {
        return variantDescription;
    }

    public Integer getVariantQuantity() {
        return variantQuantity;
    }

    public String getVariantPrice() {
        return variantPrice;
    }

    public String getName() {
        return name;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public String getNote() {
        return note;
    }

    public String getStatus() {
        return status;
    }

    public OffsetDateTime getCancelledAt() {
        return cancelledAt;
    }

    public String getCancelledBy() {
        return cancelledBy;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public boolean isStockRestored() {
        return stockRestored;
    }

    public UUID getSubmissionId() {
        return submissionId;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
