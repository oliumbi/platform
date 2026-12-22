package ch.oliumbi.platform.zelglihof.products;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "product_variant", schema = "zelglihof")
public class ProductVariantEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Transient
    private boolean newEntity = true;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private ProductEntity product;

    @Column(nullable = false)
    private String name;

    private String description;

    @Column(name = "image_id")
    private UUID imageId;

    @Column(nullable = false)
    private String price;

    private Integer quantity;

    @Column(name = "archived_at")
    private OffsetDateTime archivedAt;

    @Column(name = "archived_by")
    private String archivedBy;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected ProductVariantEntity() {
    }

    public ProductVariantEntity(UUID id,
                                ProductEntity product,
                                String name,
                                String description,
                                UUID imageId,
                                String price,
                                Integer quantity,
                                OffsetDateTime createdAt,
                                OffsetDateTime updatedAt) {
        this.id = id;
        this.product = product;
        this.name = name;
        this.description = description;
        this.imageId = imageId;
        this.price = price;
        this.quantity = quantity;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void update(String name,
                       String description,
                       UUID imageId,
                       String price,
                       Integer quantity,
                       OffsetDateTime updatedAt) {
        this.name = name;
        this.description = description;
        this.imageId = imageId;
        this.price = price;
        this.quantity = quantity;
        this.updatedAt = updatedAt;
    }

    public void archive(String actor, OffsetDateTime timestamp) {
        this.archivedAt = timestamp;
        this.archivedBy = actor;
        this.updatedAt = timestamp;
    }

    @PostLoad
    @PostPersist
    private void markPersisted() {
        newEntity = false;
    }

    @Override
    public boolean isNew() {
        return newEntity;
    }

    public UUID getId() {
        return id;
    }

    public ProductEntity getProduct() {
        return product;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public UUID getImageId() {
        return imageId;
    }

    public String getPrice() {
        return price;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    public OffsetDateTime getArchivedAt() {
        return archivedAt;
    }

    public String getArchivedBy() {
        return archivedBy;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(OffsetDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
