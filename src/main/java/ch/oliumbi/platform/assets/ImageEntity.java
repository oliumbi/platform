package ch.oliumbi.platform.assets;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "image", schema = "assets")
public class ImageEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String site;

    @Column(name = "\"public\"", nullable = false)
    private boolean publicVisible;

    @Column(nullable = false)
    private String alt;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected ImageEntity() {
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

    public String getAlt() {
        return alt;
    }
}
