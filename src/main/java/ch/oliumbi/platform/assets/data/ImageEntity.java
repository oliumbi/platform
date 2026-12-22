package ch.oliumbi.platform.assets.data;

import ch.oliumbi.platform.assets.image.ImageRendition;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "image", schema = "assets")
public class ImageEntity {

    @OneToMany(mappedBy = "image", cascade = CascadeType.ALL, orphanRemoval = true)
    private final List<ImageVariantEntity> variants = new ArrayList<>();

    @Id
    private UUID id;

    @Column(nullable = false, columnDefinition = "text")
    private String site;

    @Column(name = "\"public\"", nullable = false)
    private boolean publicVisible;

    @Column(nullable = false, columnDefinition = "text")
    private String alt = "";

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ImageEntity() {
    }

    public ImageEntity(UUID id, String site, boolean visible) {
        this(id, site, visible, "");
    }

    public ImageEntity(UUID id, String site, boolean visible, String alt) {
        this.id = id;
        this.site = site;
        this.publicVisible = visible;
        this.alt = alt == null ? "" : alt;
    }

    public UUID getId() {
        return id;
    }

    public String getSite() {
        return site;
    }

    public boolean isPublicVisible() {
        return publicVisible;
    }

    public void setPublicVisible(boolean publicVisible) {
        this.publicVisible = publicVisible;
    }

    public String getAlt() {
        return alt;
    }

    public void setAlt(String alt) {
        this.alt = alt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public List<ImageVariantEntity> getVariants() {
        return variants;
    }

    public void addVariant(ImageRendition rendition) {
        variants.add(new ImageVariantEntity(this, rendition));
    }
}
