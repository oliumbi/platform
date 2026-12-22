package ch.oliumbi.platform.messaging;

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

    @Column(nullable = false)
    private String site;

    @Column(nullable = false)
    private String type;

    @Column(nullable = false)
    private String sender;

    @Column(nullable = false)
    private String recipient;

    @Column(name = "reply_to")
    private String replyTo;

    @Column(nullable = false)
    private String subject;

    @Column(nullable = false, columnDefinition = "text")
    private String text;

    @Column(columnDefinition = "text")
    private String html;

    @Column(nullable = false)
    private String mailbox;

    @Column(name = "correlation_id")
    private UUID correlationId;

    @Column(name = "created_at", nullable = false)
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
        this.mailbox = message.mailbox() == null || message.mailbox().isBlank() ? "default" : message.mailbox();
        this.correlationId = message.correlationId();
        this.createdAt = now;
        this.updatedAt = now;
    }
}
