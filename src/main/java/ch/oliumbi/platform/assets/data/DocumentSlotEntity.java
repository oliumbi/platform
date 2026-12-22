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
@Table(name = "document_slot", schema = "jublawoma")
public class DocumentSlotEntity {

    @Id
    @Column(name = "key", nullable = false, columnDefinition = "text")
    private String key;

    @Column(name = "document_id")
    private UUID documentId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected DocumentSlotEntity() {
    }

    public DocumentSlotEntity(String key, UUID documentId) {
        this.key = key;
        this.documentId = documentId;
    }

    public String getKey() {
        return key;
    }

    public UUID getDocumentId() {
        return documentId;
    }

    public void setDocumentId(UUID documentId) {
        this.documentId = documentId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
