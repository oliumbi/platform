package ch.oliumbi.platform.assets.data;

import ch.oliumbi.platform.assets.image.ImageFormat;
import ch.oliumbi.platform.assets.image.ImageRendition;
import ch.oliumbi.platform.assets.image.ImageSize;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(
        name = "image_variant",
        schema = "assets",
        uniqueConstraints = @UniqueConstraint(columnNames = {"image_id", "size"}))
public class ImageVariantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "image_id", nullable = false)
    private ImageEntity image;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "text")
    private ImageSize size;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "text")
    private ImageFormat format;

    @Column(name = "file_key", nullable = false, columnDefinition = "text")
    private String fileKey;

    @Column(nullable = false)
    private int width;

    @Column(nullable = false)
    private int height;

    @Column(name = "byte_count", nullable = false)
    private long byteCount;

    @Column(nullable = false, columnDefinition = "text")
    private String checksum;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ImageVariantEntity() {}

    public ImageVariantEntity(ImageEntity image, ImageRendition rendition) {
        this.image = image;
        this.size = rendition.size();
        this.format = rendition.format();
        this.fileKey = rendition.file().key();
        this.width = rendition.width();
        this.height = rendition.height();
        this.byteCount = rendition.file().bytes();
        this.checksum = rendition.file().checksum();
    }

    public UUID getId() {
        return id;
    }

    public ImageEntity getImage() {
        return image;
    }

    public ImageSize getSize() {
        return size;
    }

    public ImageFormat getFormat() {
        return format;
    }

    public String getFileKey() {
        return fileKey;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public long getByteCount() {
        return byteCount;
    }

    public String getChecksum() {
        return checksum;
    }
}
