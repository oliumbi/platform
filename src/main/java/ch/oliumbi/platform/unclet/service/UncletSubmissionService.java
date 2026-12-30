package ch.oliumbi.platform.unclet.service;

import ch.oliumbi.platform.messaging.api.EmailHtml;
import ch.oliumbi.platform.messaging.api.EmailMessage;
import ch.oliumbi.platform.messaging.api.QueueService;
import ch.oliumbi.platform.messaging.api.TemplateService;
import ch.oliumbi.platform.notifications.api.NotificationContent;
import ch.oliumbi.platform.notifications.api.NotificationsService;
import ch.oliumbi.platform.shared.web.ApiException;
import ch.oliumbi.platform.unclet.inquiries.InquirySubmissionRequest;
import ch.oliumbi.platform.unclet.inquiries.InquirySubmissionResponse;
import ch.oliumbi.platform.unclet.reviews.ReviewSubmissionRequest;
import ch.oliumbi.platform.unclet.reviews.ReviewSubmissionResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Public form intake for Uncle-T. JdbcTemplate stays here because the writes
 * depend on PostgreSQL {@code ON CONFLICT DO NOTHING} for race-safe idempotency
 * inside the same transaction as the notification enqueue.
 */
@Service
public class UncletSubmissionService {

    private final JdbcTemplate jdbc;
    private final NotificationsService notifications;
    private final QueueService queue;
    private final TemplateService templates;
    private final String inbox;
    private final String sender;

    public UncletSubmissionService(
            JdbcTemplate jdbc,
            NotificationsService notifications,
            QueueService queue,
            TemplateService templates,
            @Value("${UNCLET_REQUESTS_EMAIL:info@uncle-t.ch}") String inbox,
            @Value("${MESSAGING_SENDER_EMAIL:}") String sender) {
        this.jdbc = jdbc;
        this.notifications = notifications;
        this.queue = queue;
        this.templates = templates;
        this.inbox = inbox == null || inbox.isBlank() ? "info@uncle-t.ch" : inbox.trim();
        this.sender = sender == null || sender.isBlank() ? this.inbox : sender.trim();
    }

    @Transactional
    public InquirySubmissionResponse submitInquiry(InquirySubmissionRequest request) {
        var date = validateDate(request.date(), LocalDate.now());
        var reference = referenceFor(request.submissionId());
        if (isHoneypot(request.website()) || inquiryExists(request.submissionId())) {
            return acceptedInquiry(reference);
        }
        var inquiryId = UUID.randomUUID();
        if (!insertInquiry(request, date, inquiryId)) {
            return acceptedInquiry(reference);
        }
        notifyInquiry(request, inquiryId, reference);
        return acceptedInquiry(reference);
    }

    @Transactional
    public ReviewSubmissionResponse submitReview(ReviewSubmissionRequest request) {
        if (isHoneypot(request.website())) {
            return new ReviewSubmissionResponse("accepted");
        }
        var now = OffsetDateTime.now();
        jdbc.update(
                """
                INSERT INTO unclet.review (id, stars, name, description, visible, submission_id, created_at, updated_at)
                VALUES (?, ?, ?, ?, false, ?, ?, ?)
                ON CONFLICT (submission_id) DO NOTHING
                """,
                UUID.randomUUID(),
                request.stars(),
                request.name().trim(),
                request.description().trim(),
                request.submissionId(),
                now,
                now);
        return new ReviewSubmissionResponse("accepted");
    }

    private boolean inquiryExists(UUID submissionId) {
        return !jdbc.query(
                        "select id from unclet.inquiry where submission_id = ?",
                        (resultSet, row) -> resultSet.getObject("id", UUID.class),
                        submissionId)
                .isEmpty();
    }

    private boolean insertInquiry(InquirySubmissionRequest request, LocalDate date, UUID inquiryId) {
        var now = OffsetDateTime.now();
        var inserted = jdbc.update(
                """
                INSERT INTO unclet.inquiry (id, status, name, email, phone, event_on, location, guest_count, note, submission_id, created_at, updated_at)
                VALUES (?, 'new', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (submission_id) DO NOTHING
                """,
                inquiryId,
                request.name().trim(),
                request.email().trim().toLowerCase(),
                request.phone().trim(),
                date,
                blankToNull(request.location()),
                request.guests(),
                blankToNull(request.note()),
                request.submissionId(),
                now,
                now);
        return inserted != 0;
    }

    private void notifyInquiry(InquirySubmissionRequest request, UUID inquiryId, String reference) {
        var values = inquiryValues(request, reference);
        var notificationText = templates.render("unclet.inquiry.notification@v1", values);
        var notificationBody = java.util.stream.Stream.of(
                        request.email().trim(),
                        request.phone().trim(),
                        request.date() == null ? "" : request.date(),
                        request.guests() + " G\u00e4ste",
                        blankToEmpty(request.note()))
                .filter(value -> !value.isEmpty())
                .collect(java.util.stream.Collectors.joining(" \u00b7 "));
        notifications.dispatch(
                new NotificationContent(
                        "unclet.inquiry",
                        "unclet",
                        "inquiry",
                        inquiryId,
                        "Neue Anfrage von " + request.name().trim(),
                        notificationBody),
                recipient -> new EmailMessage(
                        "unclet",
                        sender,
                        recipient.email(),
                        blankToNull(request.email()),
                        "Neue Anfrage",
                        notificationText,
                        EmailHtml.transactional(EmailHtml.Site.STUDIO, notificationText),
                        "default",
                        null));
        var confirmationText = templates.render("unclet.inquiry.confirmation@v1", values);
        queue.enqueue(new EmailMessage(
                "unclet",
                sender,
                request.email().trim(),
                inbox,
                "Deine Anfrage bei Uncle-T",
                confirmationText,
                EmailHtml.transactional(EmailHtml.Site.UNCLET, confirmationText),
                "default",
                null));
    }

    private static InquirySubmissionResponse acceptedInquiry(String reference) {
        return new InquirySubmissionResponse("accepted", reference);
    }

    static boolean isHoneypot(String website) {
        return website != null && !website.isEmpty();
    }

    static Map<String, Object> inquiryValues(InquirySubmissionRequest request, String reference) {
        return Map.of(
                "name", request.name().trim(),
                "email", request.email().trim(),
                "phone", request.phone().trim(),
                "date", request.date() == null ? "" : request.date(),
                "location", blankToEmpty(request.location()),
                "guests", request.guests(),
                "note", blankToEmpty(request.note()),
                "reference", reference);
    }

    static LocalDate validateDate(String date, LocalDate today) {
        if (date == null || date.isBlank()) {
            return null;
        }
        try {
            var parsed = LocalDate.parse(date);
            if (parsed.isBefore(today)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", "Date must not be in the past");
            }
            return parsed;
        } catch (DateTimeParseException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", "Invalid date");
        }
    }

    public static String referenceFor(UUID submissionId) {
        try {
            var digest = MessageDigest.getInstance("SHA-256")
                    .digest(submissionId.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest).substring(0, 12).toUpperCase();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String blankToEmpty(String value) {
        return value == null ? "" : value.trim();
    }
}
