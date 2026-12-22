package ch.oliumbi.platform.unclet.showcases;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class ShowcaseImageId implements Serializable {

    @Column(name = "showcase_id", nullable = false)
    private UUID showcaseId;

    @Column(name = "image_id", nullable = false)
    private UUID imageId;

    protected ShowcaseImageId() {
    }

    public ShowcaseImageId(UUID showcaseId, UUID imageId) {
        this.showcaseId = showcaseId;
        this.imageId = imageId;
    }

    public UUID getShowcaseId() {
        return showcaseId;
    }

    public UUID getImageId() {
        return imageId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ShowcaseImageId that)) {
            return false;
        }
        return Objects.equals(showcaseId, that.showcaseId) && Objects.equals(imageId, that.imageId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(showcaseId, imageId);
    }
}
