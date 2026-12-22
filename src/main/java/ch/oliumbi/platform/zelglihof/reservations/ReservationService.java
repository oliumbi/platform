package ch.oliumbi.platform.zelglihof.reservations;

import ch.oliumbi.platform.messaging.api.QueueService;
import ch.oliumbi.platform.notifications.api.NotificationContent;
import ch.oliumbi.platform.notifications.api.NotificationsService;
import ch.oliumbi.platform.zelglihof.products.ProductRepository;
import ch.oliumbi.platform.zelglihof.products.ProductVariantEntity;
import ch.oliumbi.platform.zelglihof.products.ProductVariantRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReservationService {

    private static final String SITE = "zelglihof";
    private static final String NOTIFICATION_EVENT = "zelglihof.reservation";
    private static final String NOTIFICATION_ENTITY = "product-reservation";

    private final ProductRepository products;
    private final ProductVariantRepository variants;
    private final ProductReservationRepository reservations;
    // JdbcTemplate stays only for the ON CONFLICT (submission_id) reservation
    // insert and the conditional stock decrement in this public write path.
    private final JdbcTemplate jdbc;
    private final NotificationsService notifications;
    private final QueueService queue;
    private final ReservationEmails emails;
    private final String inboxEmail;
    private final String senderEmail;

    public ReservationService(ProductRepository products,
                              ProductVariantRepository variants,
                              ProductReservationRepository reservations,
                              JdbcTemplate jdbc,
                              NotificationsService notifications,
                              QueueService queue,
                              ReservationEmails emails,
                              @Value("${ZELGLIHOF_REQUESTS_EMAIL:hof@zelglihof-maegenwil.ch}") String inboxEmail,
                              @Value("${MESSAGING_SENDER_EMAIL:${ZELGLIHOF_REQUESTS_EMAIL:hof@zelglihof-maegenwil.ch}}") String senderEmail) {
        this.products = products;
        this.variants = variants;
        this.reservations = reservations;
        this.jdbc = jdbc;
        this.notifications = notifications;
        this.queue = queue;
        this.emails = emails;
        this.inboxEmail = inboxEmail;
        this.senderEmail = senderEmail;
    }

    @Transactional
    public ReservationResponse reserve(ReservationRequest input) {
        var reference = referenceFor(input.submissionId());
        var reserved = ReservationResponse.reserved(reference);

        // Honeypot: a filled hidden field marks a scripted submit. Return the
        // success shape without writes, stock movement or email.
        if (input.website() != null && !input.website().isEmpty()) {
            return reserved;
        }

        // Lock first so concurrent fills serialize; the replay check runs
        // after the lock so a retry observes the original reserved outcome.
        var locked = variants.lockForReservation(input.productId(), input.variantId());
        if (reservations.existsBySubmissionId(input.submissionId())) {
            return reserved;
        }
        if (locked.isEmpty()) {
            return ReservationResponse.unavailable();
        }

        var variant = locked.get();
        var product = variant.getProduct();
        var stock = variant.getQuantity();
        var available = product.isVisible()
                && product.isReservable()
                && products.isReservationWindowOpen(product.getId());
        if (!available || (stock != null && stock < input.quantity())) {
            return ReservationResponse.unavailable();
        }

        var now = OffsetDateTime.now();
        var reservationId = UUID.randomUUID();
        // Insert before decrement so a lost unique-submission race leaves no
        // second stock movement and no second emails.
        if (!insertReservation(reservationId, input, variant, now)) {
            return reserved;
        }
        jdbc.update("""
                UPDATE zelglihof.product_variant
                SET quantity = quantity - ?, updated_at = ?
                WHERE id = ? AND quantity IS NOT NULL
                """, input.quantity(), now, input.variantId());

        notifications.dispatch(
                new NotificationContent(
                        NOTIFICATION_EVENT,
                        SITE,
                        NOTIFICATION_ENTITY,
                        reservationId,
                        "Neue Reservation: " + product.getName(),
                        input.name() + " \u00b7 " + input.quantity() + " x " + variant.getName() + "\n" + input.phone()),
                recipient -> emails.notification(input, variant, reference, recipient.email(), senderEmail));

        if (input.email() != null && !input.email().isBlank()) {
            queue.enqueue(emails.confirmation(input, variant, reference, inboxEmail, senderEmail));
        }
        return reserved;
    }

    private boolean insertReservation(UUID reservationId,
                                      ReservationRequest input,
                                      ProductVariantEntity variant,
                                      OffsetDateTime now) {
        var email = input.email() == null || input.email().isBlank() ? null : input.email();
        var note = input.note() == null || input.note().isBlank() ? null : input.note();
        return jdbc.update("""
                INSERT INTO zelglihof.product_reservation (
                    id, product_id, product_variant_id, product_name, variant_name,
                    variant_description, variant_quantity, variant_price, name, phone,
                    email, quantity, note, status, submission_id, created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'new', ?, ?, ?)
                ON CONFLICT (submission_id) DO NOTHING
                """,
                reservationId,
                input.productId(),
                input.variantId(),
                variant.getProduct().getName(),
                variant.getName(),
                variant.getDescription(),
                variant.getQuantity(),
                variant.getPrice(),
                input.name(),
                input.phone(),
                email,
                input.quantity(),
                note,
                input.submissionId(),
                now,
                now) > 0;
    }

    public static String referenceFor(UUID submissionId) {
        try {
            var digest = MessageDigest.getInstance("SHA-256")
                    .digest(submissionId.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().withUpperCase().formatHex(digest).substring(0, 12);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
