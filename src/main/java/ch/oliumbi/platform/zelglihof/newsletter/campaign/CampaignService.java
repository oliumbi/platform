package ch.oliumbi.platform.zelglihof.newsletter.campaign;

import ch.oliumbi.platform.messaging.api.QueueService;
import ch.oliumbi.platform.shared.studio.StudioSupport;
import ch.oliumbi.platform.shared.web.ApiException;
import ch.oliumbi.platform.zelglihof.newsletter.subscriber.NewsletterEmails;
import ch.oliumbi.platform.zelglihof.publicread.PageResponse;
import ch.oliumbi.platform.zelglihof.publicread.ZelglihofTimes;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CampaignService {

    static final int RECIPIENT_LIMIT = 500;
    private static final int RECIPIENT_BATCH_SIZE = 100;
    private static final Set<String> STATUSES = Set.of("draft", "queued", "sent", "failed");

    private final CampaignRepository campaigns;
    private final NewsletterEmails emails;
    private final QueueService queue;

    public CampaignService(CampaignRepository campaigns, NewsletterEmails emails, QueueService queue) {
        this.campaigns = campaigns;
        this.emails = emails;
        this.queue = queue;
    }

    @Transactional(readOnly = true)
    public PageResponse<CampaignResponse> list(int page, int size, String search, String status) {
        validatePage(page);
        validateSize(size);
        var normalizedStatus = normalizeStatus(status);
        var searchValue = StudioSupport.search(search);
        var rows = campaigns.list(page, size, size + 1, searchValue, normalizedStatus);
        var nextPage = rows.size() > size ? page + 1 : null;
        var items = rows.subList(0, Math.min(rows.size(), size));
        return new PageResponse<>(items.stream().map(CampaignResponse::from).toList(), nextPage);
    }

    private static void validatePage(int page) {
        if (page < 0) {
            throw validation("page must not be negative");
        }
    }

    private static void validateSize(int size) {
        if (size < 1 || size > StudioSupport.MAX_PAGE_SIZE) {
            throw validation("size must be between 1 and " + StudioSupport.MAX_PAGE_SIZE);
        }
    }

    private static String normalizeStatus(String status) {
        var normalized =
                status == null || status.isBlank() ? null : status.trim().toLowerCase(Locale.ROOT);
        if (normalized != null && !STATUSES.contains(normalized)) {
            throw validation("status is invalid");
        }
        return normalized;
    }

    @Transactional(readOnly = true)
    public CampaignResponse get(UUID id) {
        var campaign = campaigns.get(id);
        if (campaign == null) {
            throw notFound();
        }
        return CampaignResponse.from(campaign);
    }

    @Transactional
    public CampaignResponse create(CampaignRequest request) {
        var id = UUID.randomUUID();
        campaigns.insert(id, request.subject(), request.body(), Instant.now());
        var campaign = campaigns.get(id);
        if (campaign == null) {
            throw new IllegalStateException("Campaign was not created");
        }
        return CampaignResponse.from(campaign);
    }

    @Transactional
    public CampaignResponse update(UUID id, CampaignUpdateRequest request) {
        var expectedUpdatedAt = ZelglihofTimes.parseInstant(request.updatedAt(), "updatedAt");
        var updated = campaigns.update(id, request.subject(), request.body(), expectedUpdatedAt);
        if (updated != null) {
            return CampaignResponse.from(updated);
        }
        var current = campaigns.get(id);
        if (current == null) {
            throw notFound();
        }
        // Legacy checked the optimistic token before the draft guard.
        if (!current.updatedAt().equals(expectedUpdatedAt)) {
            throw new ApiException(HttpStatus.CONFLICT, "conflict.stale", "Record changed since it was loaded");
        }
        if (!"draft".equals(current.status())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "auth.forbidden", "Only draft campaigns can be edited");
        }
        throw new ApiException(HttpStatus.CONFLICT, "conflict.stale", "Record changed since it was loaded");
    }

    @Transactional
    public void delete(UUID id) {
        if (campaigns.deleteDraft(id) > 0) {
            return;
        }
        var current = campaigns.get(id);
        if (current == null) {
            throw notFound();
        }
        if (!"draft".equals(current.status())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "auth.forbidden", "Only draft campaigns can be deleted");
        }
        throw new ApiException(HttpStatus.CONFLICT, "conflict.stale", "Record changed since it was loaded");
    }

    @Transactional
    public CampaignSendResponse send(UUID id, String expectedUpdatedAtValue) {
        var expectedUpdatedAt = ZelglihofTimes.parseInstant(expectedUpdatedAtValue, "updatedAt");
        var campaign = campaigns.lock(id);
        if (campaign == null) {
            throw notFound();
        }
        if (!"draft".equals(campaign.status())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "auth.forbidden", "Only draft campaigns can be sent");
        }
        if (!campaign.updatedAt().equals(expectedUpdatedAt)) {
            return CampaignSendResponse.staleDraft();
        }
        var recipientCount = campaigns.countActiveRecipients();
        if (recipientCount > RECIPIENT_LIMIT) {
            return CampaignSendResponse.tooLarge(recipientCount, RECIPIENT_LIMIT);
        }
        var count = queueRecipients(campaign);
        campaigns.markQueued(id, count, Instant.now());
        return CampaignSendResponse.queued(count, campaign.updatedAt().toString());
    }

    @Transactional
    public CampaignTestResponse test(UUID id, String actorEmail) {
        var campaign = campaigns.get(id);
        if (campaign == null) {
            throw notFound();
        }
        var normalizedEmail = actorEmail.trim().toLowerCase(Locale.ROOT);
        var recipient = campaigns.recipientByEmail(normalizedEmail);
        var unsubscribeToken = recipient == null ? null : recipient.unsubscribeToken();
        queue.enqueue(emails.campaignTest(campaign.subject(), campaign.body(), normalizedEmail, unsubscribeToken));
        return new CampaignTestResponse("queued");
    }

    @Transactional(readOnly = true)
    public CampaignDeliveryResponse delivery(UUID id, boolean canViewMessages) {
        var campaign = campaigns.get(id);
        if (campaign == null) {
            throw notFound();
        }
        var summary = campaigns.deliveryCounts(id);
        var failedMessages = failedMessages(id);
        var total = Math.max(campaign.recipientCount(), summary.total());
        // Retention removes terminal messages after 180 days; the stored
        // recipient_count survives but says nothing about still-pending work, so
        // an empty message set must not be reported as all recipients pending.
        var purged = summary.total() == 0 && campaign.recipientCount() > 0;
        var pending = purged ? 0 : Math.max(0, total - summary.sent() - summary.failed());
        return new CampaignDeliveryResponse(
                total, summary.sent(), summary.failed(), pending, failedMessages, canViewMessages);
    }

    private List<FailedMessageResponse> failedMessages(UUID id) {
        return campaigns.failedMessages(id, 20).stream()
                .map(CampaignService::failedMessage)
                .toList();
    }

    private int queueRecipients(CampaignRepository.CampaignRow campaign) {
        UUID afterId = null;
        var count = 0;
        while (true) {
            var recipients = campaigns.recipients(afterId, RECIPIENT_BATCH_SIZE);
            if (recipients.isEmpty()) {
                return count;
            }
            for (var recipient : recipients) {
                queue.enqueue(emails.campaign(
                        campaign.id(),
                        campaign.subject(),
                        campaign.body(),
                        recipient.email(),
                        recipient.unsubscribeToken()));
            }
            count += recipients.size();
            afterId = recipients.getLast().id();
            if (recipients.size() < RECIPIENT_BATCH_SIZE) {
                return count;
            }
        }
    }

    private static FailedMessageResponse failedMessage(CampaignRepository.FailedMessageRow message) {
        return new FailedMessageResponse(
                message.id(), message.recipient(), message.subject(), message.attemptCount(), message.finishedAt());
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "resource.not_found", "Campaign not found");
    }

    private static ApiException validation(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", message);
    }
}
