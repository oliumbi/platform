package ch.oliumbi.platform.zelglihof.newsletter.subscriber;

import ch.oliumbi.platform.messaging.api.QueueService;
import ch.oliumbi.platform.shared.web.ApiException;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NewsletterService {

    private final SubscriberRepository subscribers;
    private final QueueService queue;
    private final NewsletterEmails emails;

    public NewsletterService(SubscriberRepository subscribers,
                             QueueService queue,
                             NewsletterEmails emails) {
        this.subscribers = subscribers;
        this.queue = queue;
        this.emails = emails;
    }

    @Transactional
    public SubscriptionResponse request(String email, String website) {
        var normalized = email.trim().toLowerCase(java.util.Locale.ROOT);
        // Honeypot: a filled hidden field marks a scripted submit; return the
        // success shape without row writes or queued email.
        if (website != null && !website.isEmpty()) {
            return new SubscriptionResponse("confirmation-sent");
        }
        var now = Instant.now();
        subscribers.lockEmail(normalized);
        var existing = subscribers.findByEmailForUpdate(normalized);
        if (existing != null) {
            if ("active".equals(existing.status())) {
                return new SubscriptionResponse("suppressed");
            }
            if ("pending".equals(existing.status())
                    && now.toEpochMilli() - existing.requestedAt().toEpochMilli() < NewsletterTokens.RESEND_DELAY_MS) {
                return new SubscriptionResponse("suppressed");
            }
        }
        var token = NewsletterTokens.newToken();
        // A re-subscribe keeps the stored unsubscribe token so links in already
        // delivered emails stay valid; a new subscriber gets a fresh token.
        var unsubscribeToken = existing == null ? NewsletterTokens.newToken() : existing.unsubscribeToken();
        subscribers.upsertRequest(normalized, NewsletterTokens.hash(token), unsubscribeToken, now);
        queue.enqueue(emails.confirmation(normalized, token));
        return new SubscriptionResponse("confirmation-sent");
    }

    @Transactional
    public ConfirmationResponse confirm(String token) {
        var subscriber = subscribers.findByConfirmationHashForUpdate(NewsletterTokens.hash(token));
        if (subscriber == null) {
            return new ConfirmationResponse("invalid");
        }
        if ("active".equals(subscriber.status())) {
            return new ConfirmationResponse("already-confirmed");
        }
        if (!"pending".equals(subscriber.status())) {
            return new ConfirmationResponse("invalid");
        }
        var now = Instant.now();
        if (now.toEpochMilli() - subscriber.requestedAt().toEpochMilli()
                > NewsletterTokens.CONFIRMATION_LIFETIME_MS) {
            return new ConfirmationResponse("expired");
        }
        subscribers.confirm(subscriber.id(), now);
        queue.enqueue(emails.welcome(subscriber.email(), subscriber.unsubscribeToken()));
        return new ConfirmationResponse("confirmed");
    }

    @Transactional
    public UnsubscribeResponse unsubscribe(String token) {
        var subscriber = subscribers.findByUnsubscribeTokenForUpdate(token);
        if (subscriber == null) {
            return new UnsubscribeResponse("invalid");
        }
        if ("unsubscribed".equals(subscriber.status())) {
            return new UnsubscribeResponse("already-unsubscribed");
        }
        subscribers.unsubscribe(subscriber.id(), Instant.now());
        return new UnsubscribeResponse("unsubscribed");
    }

    @Transactional
    public UnsubscribeResponse unsubscribeById(java.util.UUID id) {
        var subscriber = subscribers.findByIdForUpdate(id);
        if (subscriber == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "resource.not_found", "Subscriber not found");
        }
        subscribers.unsubscribe(id, Instant.now());
        return new UnsubscribeResponse("unsubscribed");
    }
}
