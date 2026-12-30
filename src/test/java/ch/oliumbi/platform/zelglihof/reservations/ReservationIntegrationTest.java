package ch.oliumbi.platform.zelglihof.reservations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(
        properties = {"ZELGLIHOF_REQUESTS_EMAIL=inbox@zelglihof.test", "MESSAGING_SENDER_EMAIL=sender@zelglihof.test"})
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class ReservationIntegrationTest {

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("PLATFORM_TEST_JDBC_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("PLATFORM_TEST_DATABASE_USER"));
        registry.add("spring.datasource.password", () -> System.getenv("PLATFORM_TEST_DATABASE_PASSWORD"));
    }

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @BeforeEach
    void cleanZelglihof() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        jdbc.update("DELETE FROM studio.notification");
        jdbc.update("DELETE FROM queue.message");
        jdbc.update("DELETE FROM studio.account_notification");
        jdbc.update("DELETE FROM identity.account");
        jdbc.update("DELETE FROM zelglihof.product_reservation");
        jdbc.update("DELETE FROM zelglihof.product_variant");
        jdbc.update("DELETE FROM zelglihof.product");
    }

    @Test
    void reservesDecrementsStockAndDispatchesNotificationAndEmails() throws Exception {
        insertRecipient("team@example.test");
        var productId = insertProduct("Hofkiste", true, true, null, null, null);
        var variantId = insertVariant(productId, "Klein", 5);
        var submissionId = UUID.randomUUID();

        mvc.perform(post("/api/v1/public/zelglihof/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(submissionId, productId, variantId, 2, "anna@example.test", "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("reserved"))
                .andExpect(jsonPath("$.reference").value(referenceFor(submissionId)));

        assertThat(count("SELECT count(*) FROM zelglihof.product_reservation")).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                        "SELECT quantity FROM zelglihof.product_variant WHERE id = ?", Integer.class, variantId))
                .isEqualTo(3);
        var reservation = jdbc.queryForMap("""
                SELECT status, product_name, variant_name, variant_quantity, variant_price,
                       name, phone, email, quantity, note, submission_id
                FROM zelglihof.product_reservation WHERE submission_id = ?
                """, submissionId);
        assertThat(reservation.get("status")).isEqualTo("new");
        assertThat(reservation.get("product_name")).isEqualTo("Hofkiste");
        assertThat(reservation.get("variant_name")).isEqualTo("Klein");
        assertThat(reservation.get("variant_quantity")).isEqualTo(5);
        assertThat(reservation.get("variant_price")).isEqualTo("CHF 20.00");
        assertThat(reservation.get("name")).isEqualTo("Anna Muster");
        assertThat(reservation.get("email")).isEqualTo("anna@example.test");
        assertThat(reservation.get("quantity")).isEqualTo(2);
        assertThat(reservation.get("note")).isEqualTo("Ablage");

        var reservationId = jdbc.queryForObject(
                "SELECT id FROM zelglihof.product_reservation WHERE submission_id = ?", UUID.class, submissionId);
        var notification = jdbc.queryForMap("""
                SELECT site, event, entity, entity_id, title, body
                FROM studio.notification
                """);
        assertThat(notification.get("site")).isEqualTo("zelglihof");
        assertThat(notification.get("event")).isEqualTo("zelglihof.reservation");
        assertThat(notification.get("entity")).isEqualTo("product-reservation");
        assertThat(notification.get("entity_id")).isEqualTo(reservationId);
        assertThat((String) notification.get("title")).contains("Neue Reservation", "Hofkiste");
        assertThat((String) notification.get("body")).contains("Anna Muster", "2", "Klein");

        var messages = queuedEmails();
        assertThat(messages).hasSize(2);
        var confirmation = messages.get(0);
        assertThat(confirmation.recipient()).isEqualTo("anna@example.test");
        assertThat(confirmation.replyTo()).isEqualTo("inbox@zelglihof.test");
        assertThat(confirmation.sender()).isEqualTo("sender@zelglihof.test");
        assertThat(confirmation.subject()).isEqualTo("Deine Reservation beim Zelglihof");
        assertThat(confirmation.mailbox()).isEqualTo("default");
        assertThat(confirmation.text())
                .contains("Anna Muster\n+41 79 123 45 67\nanna@example.test\nHofkiste\nKlein\n2\nAblage\n"
                        + referenceFor(submissionId));
        assertThat(confirmation.html())
                .contains("Zelglihof", "M\u00e4genwil", "background:#f2ecdf", "Automatisch versendet vom Zelglihof");

        var team = messages.get(1);
        assertThat(team.recipient()).isEqualTo("team@example.test");
        assertThat(team.replyTo()).isEqualTo("anna@example.test");
        assertThat(team.sender()).isEqualTo("sender@zelglihof.test");
        assertThat(team.subject()).isEqualTo("Neue Reservation");
        assertThat(team.text()).contains("Anna Muster", "Hofkiste", "Klein", referenceFor(submissionId));
        assertThat(team.html())
                .contains("studio", ".oliumbi", "background:#0c0b0a", "Automatische Benachrichtigung aus Studio.");
    }

    @Test
    void replayReturnsOriginalOutcomeWithoutDuplicateWritesStockOrEmails() throws Exception {
        insertRecipient("team@example.test");
        var productId = insertProduct("Hofkiste", true, true, null, null, null);
        var variantId = insertVariant(productId, "Klein", 5);
        var submissionId = UUID.randomUUID();
        var request = body(submissionId, productId, variantId, 2, "anna@example.test", "");

        var first = mvc.perform(post("/api/v1/public/zelglihof/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("reserved"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        mvc.perform(post("/api/v1/public/zelglihof/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("reserved"))
                .andExpect(jsonPath("$.reference").value(referenceFor(submissionId)));

        assertThat(first).contains(referenceFor(submissionId));
        assertThat(count("SELECT count(*) FROM zelglihof.product_reservation")).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                        "SELECT quantity FROM zelglihof.product_variant WHERE id = ?", Integer.class, variantId))
                .isEqualTo(3);
        assertThat(count("SELECT count(*) FROM studio.notification")).isEqualTo(1);
        assertThat(queuedEmails()).hasSize(2);
    }

    @Test
    void unavailableWhenStockInsufficientOrOutsideWindow() throws Exception {
        insertRecipient("team@example.test");
        var productId = insertProduct("Hofkiste", true, true, null, null, null);
        var variantId = insertVariant(productId, "Klein", 1);

        mvc.perform(post("/api/v1/public/zelglihof/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(UUID.randomUUID(), productId, variantId, 2, "anna@example.test", "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("unavailable"))
                .andExpect(jsonPath("$.reference").doesNotExist());

        assertThat(count("SELECT count(*) FROM zelglihof.product_reservation")).isZero();
        assertThat(jdbc.queryForObject(
                        "SELECT quantity FROM zelglihof.product_variant WHERE id = ?", Integer.class, variantId))
                .isEqualTo(1);
        assertThat(count("SELECT count(*) FROM studio.notification")).isZero();
        assertThat(queuedEmails()).isEmpty();

        var now = OffsetDateTime.now();
        var futureProductId = insertProduct("Saisonkiste", true, true, now.plusDays(1), null, null);
        var futureVariantId = insertVariant(futureProductId, "Gross", 5);
        mvc.perform(post("/api/v1/public/zelglihof/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(UUID.randomUUID(), futureProductId, futureVariantId, 1, "anna@example.test", "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("unavailable"))
                .andExpect(jsonPath("$.reference").doesNotExist());

        var expiredProductId = insertProduct("Alte Kiste", true, true, null, now.minusDays(1), null);
        var expiredVariantId = insertVariant(expiredProductId, "Klein", 5);
        mvc.perform(post("/api/v1/public/zelglihof/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(
                                UUID.randomUUID(), expiredProductId, expiredVariantId, 1, "anna@example.test", "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("unavailable"));

        assertThat(count("SELECT count(*) FROM zelglihof.product_reservation")).isZero();
        assertThat(count("SELECT count(*) FROM studio.notification")).isZero();
        assertThat(queuedEmails()).isEmpty();
    }

    @Test
    void honeypotReturnsReservedShapeWithoutWrites() throws Exception {
        insertRecipient("team@example.test");
        var productId = insertProduct("Hofkiste", true, true, null, null, null);
        var variantId = insertVariant(productId, "Klein", 5);
        var submissionId = UUID.randomUUID();

        mvc.perform(post("/api/v1/public/zelglihof/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(submissionId, productId, variantId, 2, "anna@example.test", "https://spam.test")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("reserved"))
                .andExpect(jsonPath("$.reference").value(referenceFor(submissionId)));

        assertThat(count("SELECT count(*) FROM zelglihof.product_reservation")).isZero();
        assertThat(jdbc.queryForObject(
                        "SELECT quantity FROM zelglihof.product_variant WHERE id = ?", Integer.class, variantId))
                .isEqualTo(5);
        assertThat(count("SELECT count(*) FROM studio.notification")).isZero();
        assertThat(queuedEmails()).isEmpty();
    }

    @Test
    void unlimitedStockAndBlankEmailReserveWithoutConfirmation() throws Exception {
        insertRecipient("team@example.test");
        var productId = insertProduct("Hofkiste", true, true, null, null, null);
        var variantId = insertVariant(productId, "Klein", null);
        var submissionId = UUID.randomUUID();

        mvc.perform(post("/api/v1/public/zelglihof/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(submissionId, productId, variantId, 3, "", "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("reserved"));

        assertThat(jdbc.queryForObject(
                        "SELECT quantity FROM zelglihof.product_variant WHERE id = ?", Integer.class, variantId))
                .isNull();
        var reservation = jdbc.queryForMap("""
                SELECT email, variant_quantity FROM zelglihof.product_reservation WHERE submission_id = ?
                """, submissionId);
        assertThat(reservation.get("email")).isNull();
        assertThat(reservation.get("variant_quantity")).isNull();
        var messages = queuedEmails();
        assertThat(messages).hasSize(1);
        assertThat(messages.get(0).recipient()).isEqualTo("team@example.test");
        assertThat(messages.get(0).replyTo()).isNull();
    }

    @Test
    void rejectsInvalidReservationPayload() throws Exception {
        var productId = UUID.randomUUID();
        var variantId = UUID.randomUUID();

        mvc.perform(post("/api/v1/public/zelglihof/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(UUID.randomUUID(), productId, variantId, 0, "not-an-email", "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"))
                .andExpect(jsonPath("$.error.fields").isArray());

        for (var email : new String[] {"   ", "a@b"}) {
            mvc.perform(post("/api/v1/public/zelglihof/reservations")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body(UUID.randomUUID(), productId, variantId, 1, email, "")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("validation.failed"));
        }
        mvc.perform(post("/api/v1/public/zelglihof/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"submissionId":"%s","productId":"%s","variantId":"%s","name":"Anna Muster",
                                 "email":"anna@example.test","phone":"+41 79 123 45 67","quantity":1,"note":""}
                                """.formatted(UUID.randomUUID(), productId, variantId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("unavailable"));
        mvc.perform(post("/api/v1/public/zelglihof/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"submissionId":"%s","productId":"%s","variantId":"%s","name":"Anna Muster",
                                 "email":"anna@example.test","phone":"+41 79 123 45 67","quantity":1,"note":"","extra":1}
                                """.formatted(UUID.randomUUID(), productId, variantId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
    }

    private int count(String sql) {
        var value = jdbc.queryForObject(sql, Integer.class);
        return value == null ? 0 : value;
    }

    private void insertRecipient(String email) {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO identity.account (id, name, email, password_hash, enabled, created_at, updated_at)
                VALUES (?, ?, ?, 'unused', true, ?, ?)
                """, id, "editor-" + id, email, now, now);
        jdbc.update("""
                INSERT INTO identity.account_permission (account_id, permission, created_at, updated_at)
                VALUES (?, 'zelglihof.manage', ?, ?)
                """, id, now, now);
    }

    private UUID insertProduct(
            String name,
            boolean visible,
            boolean reservable,
            OffsetDateTime startsAt,
            OffsetDateTime endsAt,
            OffsetDateTime archivedAt) {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO zelglihof.product (
                    id, name, description, body, visible, reservable,
                    starts_at, ends_at, archived_at, created_at, updated_at
                )
                VALUES (?, ?, 'Beschreibung', 'Inhalt', ?, ?, ?, ?, ?, ?, ?)
                """, id, name, visible, reservable, startsAt, endsAt, archivedAt, now, now);
        return id;
    }

    private UUID insertVariant(UUID productId, String name, Integer quantity) {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO zelglihof.product_variant (
                    id, product_id, name, description, price, quantity, created_at, updated_at
                )
                VALUES (?, ?, ?, 'Variante', 'CHF 20.00', ?, ?, ?)
                """, id, productId, name, quantity, now, now);
        return id;
    }

    private static String body(
            UUID submissionId, UUID productId, UUID variantId, int quantity, String email, String website) {
        return """
                {
                  "submissionId": "%s",
                  "productId": "%s",
                  "variantId": "%s",
                  "name": "Anna Muster",
                  "email": "%s",
                  "phone": "+41 79 123 45 67",
                  "quantity": %d,
                  "note": "Ablage",
                  "website": "%s"
                }
                """.formatted(submissionId, productId, variantId, email, quantity, website);
    }

    private static String referenceFor(UUID submissionId) throws Exception {
        var digest = MessageDigest.getInstance("SHA-256")
                .digest(submissionId.toString().getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().withUpperCase().formatHex(digest).substring(0, 12);
    }

    @SuppressWarnings("unchecked")
    private java.util.List<QueuedEmailRow> queuedEmails() {
        return jdbc.query(
                """
                SELECT recipient, reply_to, sender, subject, text, html, mailbox
                FROM queue.message ORDER BY recipient
                """,
                (resultSet, row) -> new QueuedEmailRow(
                        resultSet.getString("recipient"),
                        resultSet.getString("reply_to"),
                        resultSet.getString("sender"),
                        resultSet.getString("subject"),
                        resultSet.getString("text"),
                        resultSet.getString("html"),
                        resultSet.getString("mailbox")));
    }

    private record QueuedEmailRow(
            String recipient,
            String replyTo,
            String sender,
            String subject,
            String text,
            String html,
            String mailbox) {}
}
