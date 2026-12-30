package ch.oliumbi.platform.zelglihof.inquiries;

import ch.oliumbi.platform.notifications.api.NotificationContent;
import ch.oliumbi.platform.notifications.api.NotificationsService;
import ch.oliumbi.platform.zelglihof.reservations.ReservationService;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InquiryService {

    private static final String SITE = "zelglihof";
    private static final String NOTIFICATION_EVENT = "zelglihof.inquiry";
    private static final String NOTIFICATION_ENTITY = "inquiry";

    // The Studio CRUD path uses InquiryRepository; this JdbcTemplate stays
    // only for the ON CONFLICT (submission_id) idempotent insert.
    private final JdbcTemplate jdbc;
    private final NotificationsService notifications;
    private final InquiryEmails emails;
    private final String senderEmail;

    public InquiryService(
            JdbcTemplate jdbc,
            NotificationsService notifications,
            InquiryEmails emails,
            @Value("${MESSAGING_SENDER_EMAIL:${ZELGLIHOF_REQUESTS_EMAIL:hof@zelglihof-maegenwil.ch}}")
                    String senderEmail) {
        this.jdbc = jdbc;
        this.notifications = notifications;
        this.emails = emails;
        this.senderEmail = senderEmail;
    }

    @Transactional
    public InquiryResponse submit(InquiryRequest input) {
        var reference = ReservationService.referenceFor(input.submissionId());
        var accepted = new InquiryResponse("accepted", reference);

        // Honeypot: a filled hidden field marks a scripted submit; return the
        // success shape without writes or notifications.
        if (input.website() != null && !input.website().isEmpty()) {
            return accepted;
        }

        var inquiryId = UUID.randomUUID();
        var now = OffsetDateTime.now();
        // The unique submission index absorbs a concurrent replay race to one
        // row and one notification.
        var inserted = jdbc.update(
                """
                INSERT INTO zelglihof.inquiry (
                    id, status, subject, name, phone, email, message,
                    submission_id, created_at, updated_at
                )
                VALUES (?, 'new', ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (submission_id) DO NOTHING
                """,
                inquiryId,
                input.subject(),
                input.name(),
                input.phone(),
                input.email() == null || input.email().isEmpty() ? null : input.email(),
                input.message(),
                input.submissionId(),
                now,
                now);
        if (inserted == 0) {
            return accepted;
        }

        notifications.dispatch(
                new NotificationContent(
                        NOTIFICATION_EVENT,
                        SITE,
                        NOTIFICATION_ENTITY,
                        inquiryId,
                        "Neue Anfrage von " + input.name(),
                        InquiryEmails.subjectLabel(input.subject()) + " \u00b7 " + input.message()),
                recipient -> emails.notification(input, reference, recipient.email(), senderEmail));
        return accepted;
    }
}
