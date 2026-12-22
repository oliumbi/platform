package ch.oliumbi.platform.jublawoma.donations;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "donation_item", schema = "jublawoma")
public class DonationItemEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(name = "donation_id", nullable = false)
    private UUID donationId;

    @Column(nullable = false)
    private String name;

    private String detail;

    @Column(nullable = false)
    private BigDecimal quantity;

    @Column(nullable = false)
    private BigDecimal step;

    @Column(nullable = false)
    private String unit;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Transient
    private boolean newEntity;

    protected DonationItemEntity() {
    }

    public DonationItemEntity(UUID id,
                              UUID donationId,
                              String name,
                              String detail,
                              BigDecimal quantity,
                              BigDecimal step,
                              String unit,
                              OffsetDateTime createdAt,
                              OffsetDateTime updatedAt) {
        this.id = id;
        this.donationId = donationId;
        this.name = name;
        this.detail = detail;
        this.quantity = quantity;
        this.step = step;
        this.unit = unit;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.newEntity = true;
    }

    @Override
    public boolean isNew() {
        return newEntity;
    }

    public void update(String name,
                       String detail,
                       BigDecimal quantity,
                       BigDecimal step,
                       String unit,
                       OffsetDateTime updatedAt) {
        this.name = name;
        this.detail = detail;
        this.quantity = quantity;
        this.step = step;
        this.unit = unit;
        this.updatedAt = updatedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getDonationId() {
        return donationId;
    }

    public String getName() {
        return name;
    }

    public String getDetail() {
        return detail;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public BigDecimal getStep() {
        return step;
    }

    public String getUnit() {
        return unit;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
