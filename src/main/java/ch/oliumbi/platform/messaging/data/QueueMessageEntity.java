package ch.oliumbi.platform.messaging.data;

import ch.oliumbi.platform.messaging.api.EmailMessage;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "message", schema = "queue")
public class QueueMessageEntity {

    @Id
    private UUID id;

    @Column(nullable = false, columnDefinition = "text")
    private String site;

    @Column(nullable = false, columnDefinition = "text")
    private String type;

    @Column(nullable = false, columnDefinition = "text")
    private String sender;

    @Column(nullable = false, columnDefinition = "text")
    private String recipient;

    @Column(name = "reply_to", columnDefinition = "text")
    private String replyTo;

    @Column(nullable = false, columnDefinition = "text")
    private String subject;

    @Column(nullable = false, columnDefinition = "text")
    private String text;

    @Column(columnDefinition = "text")
    private String html;

    @Column(name = "list_unsubscribe", columnDefinition = "text")
    private String listUnsubscribe;

    @Column(nullable = false, columnDefinition = "text")
    private String mailbox;

    @Column(name = "correlation_id")
    private UUID correlationId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected QueueMessageEntity() {
    }

    public QueueMessageEntity(UUID id, EmailMessage message, Instant now) {
        this.id = id;
        this.site = message.site();
        this.type = "email";
        this.sender = message.sender();
        this.recipient = message.recipient();
        this.replyTo = message.replyTo();
        this.subject = message.subject();
        this.text = message.text();
        this.html = message.html();
        this.listUnsubscribe = message.listUnsubscribe();
        this.mailbox = message.mailbox() == null || message.mailbox().isBlank() ? "default" : message.mailbox();
        this.correlationId = message.correlationId();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public String getSite() {
        return site;
    }

    public String getType() {
        return type;
    }

    public String getSender() {
        return sender;
    }

    public String getRecipient() {
        return recipient;
    }

    public String getReplyTo() {
        return replyTo;
    }

    public String getSubject() {
        return subject;
    }

    public String getText() {
        return text;
    }

    public String getHtml() {
        return html;
    }

    public String getListUnsubscribe() {
        return listUnsubscribe;
    }

    public String getMailbox() {
        return mailbox;
    }

    public UUID getCorrelationId() {
        return correlationId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
