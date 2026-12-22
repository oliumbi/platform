package ch.oliumbi.platform.unclet.showcases;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "showcase_image", schema = "unclet")
public class ShowcaseImageEntity {

    @EmbeddedId
    private ShowcaseImageId id;

    @Column(nullable = false)
    private String description;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected ShowcaseImageEntity() {
    }

    public ShowcaseImageId getId() {
        return id;
    }

    public String getDescription() {
        return description;
    }
}
