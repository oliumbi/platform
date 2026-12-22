package ch.oliumbi.platform.unclet.service;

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
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UncletSubmissionService {

    private final JdbcTemplate jdbc;
    private final NotificationsService notifications;
    private final QueueService queue;
    private final TemplateService templates;

    public UncletSubmissionService(JdbcTemplate jdbc,
                                   NotificationsService notifications,
                                   QueueService queue,
                                   TemplateService templates) {
        this.jdbc = jdbc;
        this.notifications = notifications;
        this.queue = queue;
        this.templates = templates;
    }

    @Transactional
    public InquirySubmissionResponse submitInquiry(InquirySubmissionRequest request) {
        var date = validateDate(request.date());
        var reference = referenceFor(request.submissionId());
        if (request.website() != null && !request.website().isBlank()) {
            return new InquirySubmissionResponse("accepted", reference);
        }
        var existing = jdbc.query("select id from unclet.inquiry where submission_id = ?",
                (resultSet, row) -> resultSet.getObject("id", UUID.class), request.submissionId());
        if (!existing.isEmpty()) {
            return new InquirySubmissionResponse("accepted", reference);
        }

        var inquiryId = UUID.randomUUID();
        var now = OffsetDateTime.now();
        var inserted = jdbc.update("""
                INSERT INTO unclet.inquiry (id, status, name, email, phone, event_on, location, guest_count, note, submission_id, created_at, updated_at)
                VALUES (?, 'new', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (submission_id) DO NOTHING
                """, inquiryId, request.name().trim(), request.email().trim().toLowerCase(), request.phone().trim(),
                date, blankToNull(request.location()), request.guests(), blankToNull(request.note()),
                request.submissionId(), now, now);
        if (inserted == 0) {
            return new InquirySubmissionResponse("accepted", reference);
        }

        var inbox = env("UNCLET_REQUESTS_EMAIL", "info@uncle-t.ch");
        var sender = env("MESSAGING_SENDER_EMAIL", inbox);
        var values = Map.<String, Object>of(
                "name", request.name().trim(),
                "email", request.email().trim(),
                "phone", request.phone().trim(),
                "date", request.date() == null ? "" : request.date(),
                "location", blankToEmpty(request.location()),
                "guests", request.guests(),
                "note", blankToEmpty(request.note()),
                "reference", reference);
        var notificationText = templates.render("unclet.inquiry.notification@v1", values);
        notifications.dispatch(
                new NotificationContent("unclet.inquiry", "unclet", "inquiry", inquiryId, "Neue Eventanfrage", notificationText),
                recipient -> new EmailMessage(
                        "unclet", sender, recipient.email(), blankToNull(request.email()),
                        "Neue Eventanfrage", notificationText, html(notificationText), "default", null));

        var confirmationText = templates.render("unclet.inquiry.confirmation@v1", values);
        queue.enqueue(new EmailMessage(
                "unclet", sender, request.email().trim(), inbox,
                "Deine Anfrage bei Uncle-T", confirmationText, html(confirmationText), "default", null));
        return new InquirySubmissionResponse("accepted", reference);
    }

    @Transactional
    public ReviewSubmissionResponse submitReview(ReviewSubmissionRequest request) {
        if (request.website() != null && !request.website().isBlank()) {
            return new ReviewSubmissionResponse("accepted");
        }
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO unclet.review (id, stars, name, description, visible, submission_id, created_at, updated_at)
                VALUES (?, ?, ?, ?, false, ?, ?, ?)
                ON CONFLICT (submission_id) DO NOTHING
                """, UUID.randomUUID(), request.stars(), request.name().trim(), request.description().trim(),
                request.submissionId(), now, now);
        return new ReviewSubmissionResponse("accepted");
    }

    private static LocalDate validateDate(String date) {
        if (date == null || date.isBlank()) {
            return null;
        }
        try {
            var parsed = LocalDate.parse(date);
            if (parsed.isBefore(LocalDate.now())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", "Date must not be in the past");
            }
            return parsed;
        } catch (DateTimeParseException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", "Invalid date");
        }
    }

    public static String referenceFor(UUID submissionId) {
        try {
            var digest = MessageDigest.getInstance("SHA-256").digest(submissionId.toString().getBytes(StandardCharsets.UTF_8));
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

    private static String env(String name, String fallback) {
        var value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }

    private static String html(String text) {
        return "<p>" + text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#039;").replace("\n", "<br>") + "</p>";
    }
}
