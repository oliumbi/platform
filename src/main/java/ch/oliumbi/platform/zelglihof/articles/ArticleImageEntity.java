package ch.oliumbi.platform.zelglihof.articles;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.OffsetDateTime;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "article_image", schema = "zelglihof")
public class ArticleImageEntity implements Persistable<ArticleImageId> {

    @EmbeddedId
    private ArticleImageId id;

    @Transient
    private boolean newEntity = true;

    @Column(nullable = false)
    private String description;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected ArticleImageEntity() {
    }

    public ArticleImageEntity(ArticleImageId id,
                              String description,
                              OffsetDateTime createdAt,
                              OffsetDateTime updatedAt) {
        this.id = id;
        this.description = description;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void updateDescription(String description, OffsetDateTime updatedAt) {
        this.description = description;
        this.updatedAt = updatedAt;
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

    public ArticleImageId getId() {
        return id;
    }

    public String getDescription() {
        return description;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
