package ch.oliumbi.platform.messaging.data;

import ch.oliumbi.platform.messaging.domain.DeliveryClaim;
import ch.oliumbi.platform.messaging.domain.DeliveryState;
import ch.oliumbi.platform.messaging.domain.MessageStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "message", schema = "messaging")
public class MessageEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "queue_id", nullable = false, unique = true, updatable = false)
    private UUID queueId;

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

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "text")
    private MessageStatus status;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    // Exactly one lifecycle timestamp is populated, according to status.
    @Column(name = "available_at")
    private Instant availableAt;

    @Column(name = "locked_at")
    private Instant lockedAt;

    // Producer time, independent of delivery state and persistence audit times.
    @Column(name = "requested_at", nullable = false, updatable = false)
    private Instant requestedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected MessageEntity() {}

    public MessageEntity(QueueMessageEntity request, DeliveryState initialState) {
        this.queueId = request.getId();
        this.site = request.getSite();
        this.type = request.getType();
        this.sender = request.getSender();
        this.recipient = request.getRecipient();
        this.replyTo = request.getReplyTo();
        this.subject = request.getSubject();
        this.text = request.getText();
        this.html = request.getHtml();
        this.listUnsubscribe = request.getListUnsubscribe();
        this.mailbox = request.getMailbox();
        this.correlationId = request.getCorrelationId();
        this.requestedAt = request.getCreatedAt();
        apply(initialState);
    }

    public DeliveryState state() {
        return switch (status) {
            case PENDING -> new DeliveryState.Pending(attemptCount, availableAt);
            case PROCESSING -> new DeliveryState.Processing(attemptCount, lockedAt);
            case SENT -> new DeliveryState.Sent(attemptCount, finishedAt);
            case FAILED -> new DeliveryState.Failed(attemptCount, finishedAt);
        };
    }

    public void apply(DeliveryState state) {
        attemptCount = state.attempts();
        availableAt = null;
        lockedAt = null;
        finishedAt = null;
        switch (state) {
            case DeliveryState.Pending pending -> {
                status = MessageStatus.PENDING;
                availableAt = pending.availableAt();
            }
            case DeliveryState.Processing processing -> {
                status = MessageStatus.PROCESSING;
                lockedAt = processing.lockedAt();
            }
            case DeliveryState.Sent sent -> {
                status = MessageStatus.SENT;
                finishedAt = sent.finishedAt();
            }
            case DeliveryState.Failed failed -> {
                status = MessageStatus.FAILED;
                finishedAt = failed.finishedAt();
            }
        }
    }

    public DeliveryClaim claim() {
        if (status != MessageStatus.PROCESSING) {
            throw new IllegalStateException("Message is not processing");
        }
        return new DeliveryClaim(
                id,
                attemptCount,
                site,
                type,
                sender,
                recipient,
                replyTo,
                subject,
                text,
                html,
                listUnsubscribe,
                mailbox,
                correlationId);
    }

    public UUID getId() {
        return id;
    }

    public UUID getQueueId() {
        return queueId;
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

    public MessageStatus getStatus() {
        return status;
    }

    public int getAttemptCount() {
        return attemptCount;
    }

    public Instant getAvailableAt() {
        return availableAt;
    }

    public Instant getLockedAt() {
        return lockedAt;
    }

    public Instant getRequestedAt() {
        return requestedAt;
    }

    public Instant getFinishedAt() {
        return finishedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
