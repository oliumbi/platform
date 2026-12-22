package ch.oliumbi.platform.zelglihof.articles;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class ArticleImageId implements Serializable {

    @Column(name = "article_id", nullable = false)
    private UUID articleId;

    @Column(name = "image_id", nullable = false)
    private UUID imageId;

    protected ArticleImageId() {
    }

    public ArticleImageId(UUID articleId, UUID imageId) {
        this.articleId = articleId;
        this.imageId = imageId;
    }

    public UUID getArticleId() {
        return articleId;
    }

    public UUID getImageId() {
        return imageId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ArticleImageId that)) {
            return false;
        }
        return Objects.equals(articleId, that.articleId) && Objects.equals(imageId, that.imageId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(articleId, imageId);
    }
}
