package ch.oliumbi.platform.assets.data;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "document", schema = "assets")
public class DocumentEntity {

    @Id
    private UUID id;

    @Column(nullable = false, columnDefinition = "text")
    private String site;

    @Column(name = "\"public\"", nullable = false)
    private boolean publicVisible;

    @Column(nullable = false, unique = true, columnDefinition = "text")
    private String slug;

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

    protected DocumentEntity() {
    }

    public DocumentEntity(UUID id, String site, boolean visible, String slug, long byteCount, String checksum) {
        this.id = id;
        this.site = site;
        this.publicVisible = visible;
        this.slug = slug;
        this.byteCount = byteCount;
        this.checksum = checksum;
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

    public String getSlug() {
        return slug;
    }

    public long getByteCount() {
        return byteCount;
    }

    public String getChecksum() {
        return checksum;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public String getFilename() {
        return slug + ".pdf";
    }
}
