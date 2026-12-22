package ch.oliumbi.platform.zelglihof.newsletter.subscriber;

import ch.oliumbi.platform.messaging.api.QueueService;
import ch.oliumbi.platform.shared.studio.StudioSupport;
import ch.oliumbi.platform.shared.web.ApiException;
import ch.oliumbi.platform.zelglihof.publicread.PageResponse;
import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SubscriberService {

    private static final Set<String> STATUSES = Set.of("pending", "active", "unsubscribed");

    private final SubscriberRepository subscribers;
    private final QueueService queue;
    private final NewsletterEmails emails;

    public SubscriberService(SubscriberRepository subscribers,
                             QueueService queue,
                             NewsletterEmails emails) {
        this.subscribers = subscribers;
        this.queue = queue;
        this.emails = emails;
    }

    @Transactional(readOnly = true)
    public PageResponse<SubscriberResponse> list(int page, int size, String search, String status) {
        if (page < 0) {
            throw validation("page must not be negative");
        }
        if (size < 1 || size > StudioSupport.MAX_PAGE_SIZE) {
            throw validation("size must be between 1 and " + StudioSupport.MAX_PAGE_SIZE);
        }
        var normalizedStatus = status == null || status.isBlank() ? null : status.trim().toLowerCase(Locale.ROOT);
        if (normalizedStatus != null && !STATUSES.contains(normalizedStatus)) {
            throw validation("status is invalid");
        }
        var searchValue = StudioSupport.search(search);
        var rows = subscribers.list(page, size, size + 1, searchValue, normalizedStatus);
        var nextPage = rows.size() > size ? page + 1 : null;
        var items = rows.subList(0, Math.min(rows.size(), size));
        return new PageResponse<>(items.stream().map(SubscriberResponse::from).toList(), nextPage);
    }

    @Transactional(readOnly = true)
    public SubscriberResponse get(UUID id) {
        var subscriber = subscribers.findById(id);
        if (subscriber == null) {
            throw notFound();
        }
        return SubscriberResponse.from(subscriber);
    }

    @Transactional
    public void delete(UUID id) {
        if (subscribers.delete(id) == 0) {
            throw notFound();
        }
    }

    @Transactional
    public CorrectionResponse correctEmail(UUID id, String email) {
        var normalized = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            throw validation("E-Mail is required");
        }
        try {
            // The advisory lock serializes every writer of this address, so the
            // ownership check cannot race a concurrent signup.
            subscribers.lockEmail(normalized);
            var subscriber = subscribers.findByIdForUpdate(id);
            if (subscriber == null) {
                throw notFound();
            }
            var owner = subscribers.findByEmailForUpdate(normalized);
            if (owner != null && !owner.id().equals(id)) {
                return new CorrectionResponse("conflict");
            }
            if (subscriber.email().equals(normalized)) {
                return new CorrectionResponse("corrected");
            }
            applyCorrection(id, normalized, subscriber);
            return new CorrectionResponse("corrected");
        } catch (DataIntegrityViolationException conflict) {
            return new CorrectionResponse("conflict");
        }
    }

    private void applyCorrection(UUID id, String normalized, SubscriberRepository.SubscriberRow subscriber) {
        var now = Instant.now();
        if ("unsubscribed".equals(subscriber.status())) {
            subscribers.changeEmail(id, normalized, now);
            return;
        }
        var token = NewsletterTokens.newToken();
        subscribers.restartConfirmation(id, normalized, NewsletterTokens.hash(token), now);
        queue.enqueue(emails.confirmation(normalized, token));
    }

    private static ApiException validation(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", message);
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "resource.not_found", "Subscriber not found");
    }
}
