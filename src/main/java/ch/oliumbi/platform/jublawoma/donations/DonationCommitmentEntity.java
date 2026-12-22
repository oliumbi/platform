package ch.oliumbi.platform.jublawoma.donations;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "donation_commitment", schema = "jublawoma")
public class DonationCommitmentEntity {

    @Id
    private UUID id;

    @Column(name = "donation_id")
    private UUID donationId;

    @Column(name = "donation_item_id")
    private UUID donationItemId;

    @Column(name = "donation_title", nullable = false)
    private String donationTitle;

    @Column(name = "item_name", nullable = false)
    private String itemName;

    @Column(name = "item_detail")
    private String itemDetail;

    @Column(name = "item_quantity", nullable = false)
    private BigDecimal itemQuantity;

    @Column(nullable = false)
    private BigDecimal step;

    @Column(nullable = false)
    private String unit;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String phone;

    @Column(nullable = false)
    private BigDecimal quantity;

    private String note;

    @Column(name = "submission_id")
    private UUID submissionId;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected DonationCommitmentEntity() {
    }

    public DonationCommitmentEntity(UUID id,
                                    UUID donationId,
                                    UUID donationItemId,
                                    String donationTitle,
                                    String itemName,
                                    String itemDetail,
                                    BigDecimal itemQuantity,
                                    BigDecimal step,
                                    String unit,
                                    String name,
                                    String phone,
                                    BigDecimal quantity,
                                    String note,
                                    UUID submissionId,
                                    OffsetDateTime createdAt,
                                    OffsetDateTime updatedAt) {
        this.id = id;
        this.donationId = donationId;
        this.donationItemId = donationItemId;
        this.donationTitle = donationTitle;
        this.itemName = itemName;
        this.itemDetail = itemDetail;
        this.itemQuantity = itemQuantity;
        this.step = step;
        this.unit = unit;
        this.name = name;
        this.phone = phone;
        this.quantity = quantity;
        this.note = note;
        this.submissionId = submissionId;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getDonationId() {
        return donationId;
    }

    public UUID getDonationItemId() {
        return donationItemId;
    }

    public String getDonationTitle() {
        return donationTitle;
    }

    public String getItemName() {
        return itemName;
    }

    public String getItemDetail() {
        return itemDetail;
    }

    public BigDecimal getItemQuantity() {
        return itemQuantity;
    }

    public BigDecimal getStep() {
        return step;
    }

    public String getUnit() {
        return unit;
    }

    public String getName() {
        return name;
    }

    public String getPhone() {
        return phone;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public String getNote() {
        return note;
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
