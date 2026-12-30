package ch.oliumbi.platform.jublawoma.donations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.List;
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

@SpringBootTest(properties = {"MESSAGING_SENDER_EMAIL=sender@jublawoma.test"})
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class DonationIntegrationTest {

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
    void cleanJublawoma() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        jdbc.update("DELETE FROM studio.notification");
        jdbc.update("DELETE FROM queue.message");
        jdbc.update("DELETE FROM studio.account_notification");
        jdbc.update("DELETE FROM identity.account");
        jdbc.update("DELETE FROM jublawoma.donation_commitment");
        jdbc.update("DELETE FROM jublawoma.donation_item");
        jdbc.update("DELETE FROM jublawoma.donation");
    }

    @Test
    void readsCurrentDonationWithExactDecimalAvailability() throws Exception {
        var now = OffsetDateTime.now();
        var expiredId = insertDonation("Expired", now.minusDays(5), now.minusDays(4), now.minusDays(6));
        insertDonationItem(expiredId, "Old", null, "5", "1", "Stk", now.minusDays(6));
        var futureId = insertDonation("Future", now.plusDays(4), now.plusDays(5), now.minusDays(1));
        insertDonationItem(futureId, "Later", null, "5", "1", "Stk", now.minusDays(1));

        var activeId = insertDonation("Aktion", now.minusDays(1), now.plusDays(1), now.minusDays(2));
        var itemId = insertDonationItem(activeId, "Mehl", "Bio", "10.00", "0.5", "kg", now.minusMinutes(2));
        var fullItemId = insertDonationItem(activeId, "Zucker", null, "5", "1", "kg", now.minusMinutes(1));
        insertCommitment(activeId, itemId, "Aktion", "Mehl", "10.00", "0.5", "kg", "2.5");
        insertCommitment(activeId, fullItemId, "Aktion", "Zucker", "5", "1", "kg", "7");

        mvc.perform(get("/api/v1/public/jublawoma/donations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.donation.id").value(activeId.toString()))
                .andExpect(jsonPath("$.donation.title").value("Aktion"))
                .andExpect(jsonPath("$.donation.description").value("Beschreibung"))
                .andExpect(jsonPath("$.donation.contact").value("kontakt@example.test"))
                .andExpect(jsonPath("$.donation.startsAt").isNotEmpty())
                .andExpect(jsonPath("$.donation.endsAt").isNotEmpty())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].id").value(itemId.toString()))
                .andExpect(jsonPath("$.items[0].name").value("Mehl"))
                .andExpect(jsonPath("$.items[0].detail").value("Bio"))
                .andExpect(jsonPath("$.items[0].quantity").value("10.00"))
                .andExpect(jsonPath("$.items[0].step").value("0.5"))
                .andExpect(jsonPath("$.items[0].unit").value("kg"))
                .andExpect(jsonPath("$.items[0].remaining").value("7.50"))
                .andExpect(jsonPath("$.items[1].id").value(fullItemId.toString()))
                .andExpect(jsonPath("$.items[1].remaining").value("0"));
    }

    @Test
    void returnsNoDonationWhenNoWindowIsActive() throws Exception {
        var now = OffsetDateTime.now();
        var expiredId = insertDonation("Expired", now.minusDays(2), now.minusDays(1), now.minusDays(3));
        insertDonationItem(expiredId, "Item", null, "5", "1", "Stk", now);

        mvc.perform(get("/api/v1/public/jublawoma/donations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.donation").doesNotExist())
                .andExpect(jsonPath("$.items").isEmpty());
    }

    @Test
    void commitInsertsSnapshotDispatchesNotificationAndQueuesEmail() throws Exception {
        insertRecipient("team@example.test");
        var now = OffsetDateTime.now();
        var donationId = insertDonation("Aktion", now.minusDays(1), now.plusDays(1), now.minusDays(2));
        var itemId = insertDonationItem(donationId, "Mehl", "Bio Mehl", "10.00", "0.5", "kg", now);
        var submissionId = UUID.randomUUID();

        mvc.perform(post("/api/v1/public/jublawoma/donation-commitments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(submissionId, donationId, itemId, "2.5", "Abholung", "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("committed"))
                .andExpect(jsonPath("$.reference").value(referenceFor(submissionId)));

        assertThat(count("SELECT count(*) FROM jublawoma.donation_commitment")).isEqualTo(1);
        var commitment = jdbc.queryForMap("""
                SELECT id, donation_id, donation_item_id, donation_title, item_name, item_detail,
                       item_quantity, step, unit, name, phone, quantity, note, submission_id
                FROM jublawoma.donation_commitment WHERE submission_id = ?
                """, submissionId);
        var commitmentId = (UUID) commitment.get("id");
        assertThat(commitment.get("donation_id")).isEqualTo(donationId);
        assertThat(commitment.get("donation_item_id")).isEqualTo(itemId);
        assertThat(commitment.get("donation_title")).isEqualTo("Aktion");
        assertThat(commitment.get("item_name")).isEqualTo("Mehl");
        assertThat(commitment.get("item_detail")).isEqualTo("Bio Mehl");
        assertThat(((BigDecimal) commitment.get("item_quantity")).compareTo(new BigDecimal("10.00")))
                .isZero();
        assertThat(((BigDecimal) commitment.get("step")).compareTo(new BigDecimal("0.5")))
                .isZero();
        assertThat(commitment.get("unit")).isEqualTo("kg");
        assertThat(commitment.get("name")).isEqualTo("Anna Muster");
        assertThat(commitment.get("phone")).isEqualTo("+41 79 123 45 67");
        assertThat(((BigDecimal) commitment.get("quantity")).compareTo(new BigDecimal("2.5")))
                .isZero();
        assertThat(commitment.get("note")).isEqualTo("Abholung");
        assertThat(commitment.get("submission_id")).isEqualTo(submissionId);

        var notification = jdbc.queryForMap("""
                SELECT site, event, entity, entity_id, title, body
                FROM studio.notification
                """);
        assertThat(notification.get("site")).isEqualTo("jublawoma");
        assertThat(notification.get("event")).isEqualTo("jublawoma.donation");
        assertThat(notification.get("entity")).isEqualTo("donation-commitment");
        assertThat(notification.get("entity_id")).isEqualTo(commitmentId);
        assertThat((String) notification.get("title")).contains("Neue Spenden-Zusage", "Mehl");
        assertThat((String) notification.get("body")).contains("Anna Muster", "2.5 kg", "+41 79 123 45 67", "Abholung");

        var messages = queuedEmails();
        assertThat(messages).hasSize(1);
        var email = messages.getFirst();
        assertThat(email.recipient()).isEqualTo("team@example.test");
        assertThat(email.replyTo()).isNull();
        assertThat(email.sender()).isEqualTo("sender@jublawoma.test");
        assertThat(email.subject()).isEqualTo("Neue Spenden-Zusage");
        assertThat(email.mailbox()).isEqualTo("default");
        assertThat(email.text())
                .contains("Aktion: Aktion")
                .contains("Artikel: Mehl")
                .contains("Menge: 2.5 kg")
                .contains("Name: Anna Muster")
                .contains("Telefon: +41 79 123 45 67")
                .contains("Bemerkung: Abholung")
                .contains("Referenz: " + referenceFor(submissionId));
        assertThat(email.html())
                .contains("studio", ".oliumbi", "background:#0c0b0a", "Automatische Benachrichtigung aus Studio.");

        mvc.perform(get("/api/v1/public/jublawoma/donations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].remaining").value("7.50"));
    }

    @Test
    void commitRespectsExactDecimalCapacityAndReportsOversold() throws Exception {
        insertRecipient("team@example.test");
        var now = OffsetDateTime.now();
        var donationId = insertDonation("Aktion", now.minusDays(1), now.plusDays(1), now.minusDays(2));
        var itemId = insertDonationItem(donationId, "Mehl", null, "1.5", "0.25", "kg", now);
        insertCommitment(donationId, itemId, "Aktion", "Mehl", "1.5", "0.25", "kg", "1.25");

        mvc.perform(post("/api/v1/public/jublawoma/donation-commitments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(UUID.randomUUID(), donationId, itemId, "0.25", "", "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("committed"));

        assertThat(count("SELECT count(*) FROM jublawoma.donation_commitment")).isEqualTo(2);
        assertThat(count("SELECT count(*) FROM studio.notification")).isEqualTo(1);
        assertThat(queuedEmails()).hasSize(1);

        mvc.perform(post("/api/v1/public/jublawoma/donation-commitments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(UUID.randomUUID(), donationId, itemId, "0.25", "", "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("oversold"))
                .andExpect(jsonPath("$.reference").doesNotExist());

        assertThat(count("SELECT count(*) FROM jublawoma.donation_commitment")).isEqualTo(2);
        assertThat(count("SELECT count(*) FROM studio.notification")).isEqualTo(1);
        assertThat(queuedEmails()).hasSize(1);
        mvc.perform(get("/api/v1/public/jublawoma/donations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].remaining").value("0"));
    }

    @Test
    void invalidIncrementInactiveAndNotFoundOutcomesDoNotWrite() throws Exception {
        insertRecipient("team@example.test");
        var now = OffsetDateTime.now();
        var donationId = insertDonation("Aktion", now.minusDays(1), now.plusDays(1), now.minusDays(2));
        var itemId = insertDonationItem(donationId, "Mehl", null, "10", "0.5", "kg", now);

        mvc.perform(post("/api/v1/public/jublawoma/donation-commitments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(UUID.randomUUID(), donationId, itemId, "0.3", "", "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("invalid-increment"))
                .andExpect(jsonPath("$.reference").doesNotExist());

        var expiredId = insertDonation("Expired", now.minusDays(3), now.minusDays(2), now.minusDays(4));
        var expiredItemId = insertDonationItem(expiredId, "Alt", null, "10", "1", "kg", now);
        mvc.perform(post("/api/v1/public/jublawoma/donation-commitments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(UUID.randomUUID(), expiredId, expiredItemId, "1", "", "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("inactive"))
                .andExpect(jsonPath("$.reference").doesNotExist());

        mvc.perform(post("/api/v1/public/jublawoma/donation-commitments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(UUID.randomUUID(), donationId, UUID.randomUUID(), "1", "", "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("not-found"))
                .andExpect(jsonPath("$.reference").doesNotExist());

        mvc.perform(post("/api/v1/public/jublawoma/donation-commitments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(UUID.randomUUID(), UUID.randomUUID(), itemId, "1", "", "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("not-found"));

        assertThat(count("SELECT count(*) FROM jublawoma.donation_commitment")).isZero();
        assertThat(count("SELECT count(*) FROM studio.notification")).isZero();
        assertThat(queuedEmails()).isEmpty();
    }

    @Test
    void replayReturnsCommittedOutcomeWithoutDuplicateWrites() throws Exception {
        insertRecipient("team@example.test");
        var now = OffsetDateTime.now();
        var donationId = insertDonation("Aktion", now.minusDays(1), now.plusDays(1), now.minusDays(2));
        var itemId = insertDonationItem(donationId, "Mehl", null, "10.00", "0.5", "kg", now);
        var submissionId = UUID.randomUUID();
        var request = body(submissionId, donationId, itemId, "2.5", "", "");

        mvc.perform(post("/api/v1/public/jublawoma/donation-commitments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("committed"))
                .andExpect(jsonPath("$.reference").value(referenceFor(submissionId)));

        // The window can close between the first fill and a client retry; the
        // replay still reports the original committed outcome.
        jdbc.update("""
                UPDATE jublawoma.donation
                SET starts_at = now() - interval '2 hours', ends_at = now() - interval '1 hour'
                WHERE id = ?
                """, donationId);

        mvc.perform(post("/api/v1/public/jublawoma/donation-commitments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("committed"))
                .andExpect(jsonPath("$.reference").value(referenceFor(submissionId)));

        assertThat(count("SELECT count(*) FROM jublawoma.donation_commitment")).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM studio.notification")).isEqualTo(1);
        assertThat(queuedEmails()).hasSize(1);
    }

    @Test
    void honeypotReturnsCommittedShapeWithoutWrites() throws Exception {
        insertRecipient("team@example.test");
        var now = OffsetDateTime.now();
        var donationId = insertDonation("Aktion", now.minusDays(1), now.plusDays(1), now.minusDays(2));
        var itemId = insertDonationItem(donationId, "Mehl", null, "10.00", "0.5", "kg", now);
        var submissionId = UUID.randomUUID();

        mvc.perform(post("/api/v1/public/jublawoma/donation-commitments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(submissionId, donationId, itemId, "2.5", "", "https://spam.test")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("committed"))
                .andExpect(jsonPath("$.reference").value(referenceFor(submissionId)));

        assertThat(count("SELECT count(*) FROM jublawoma.donation_commitment")).isZero();
        assertThat(count("SELECT count(*) FROM studio.notification")).isZero();
        assertThat(queuedEmails()).isEmpty();
        mvc.perform(get("/api/v1/public/jublawoma/donations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].remaining").value("10.00"));
    }

    @Test
    void rejectsInvalidCommitmentPayload() throws Exception {
        var donationId = UUID.randomUUID();
        var itemId = UUID.randomUUID();

        mvc.perform(post("/api/v1/public/jublawoma/donation-commitments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(UUID.randomUUID(), donationId, itemId, "0", "", "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"))
                .andExpect(jsonPath("$.error.fields").isArray());

        mvc.perform(post("/api/v1/public/jublawoma/donation-commitments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(UUID.randomUUID(), donationId, itemId, "not-a-number", "", "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        var missingDonation = """
                {"submissionId":"%s","itemId":"%s","name":"Anna Muster",
                 "phone":"+41 79 123 45 67","quantity":"1","note":"","website":""}
                """.formatted(UUID.randomUUID(), itemId);
        mvc.perform(post("/api/v1/public/jublawoma/donation-commitments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(missingDonation))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        var unknownField = """
                {"submissionId":"%s","donationId":"%s","itemId":"%s","name":"Anna Muster",
                 "phone":"+41 79 123 45 67","quantity":"1","note":"","website":"","extra":1}
                """.formatted(UUID.randomUUID(), donationId, itemId);
        mvc.perform(post("/api/v1/public/jublawoma/donation-commitments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unknownField))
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
                VALUES (?, 'jublawoma.manage', ?, ?)
                """, id, now, now);
    }

    private UUID insertDonation(
            String title, OffsetDateTime startsAt, OffsetDateTime endsAt, OffsetDateTime createdAt) {
        var id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO jublawoma.donation (id, title, description, contact, starts_at, ends_at, created_at, updated_at)
                VALUES (?, ?, 'Beschreibung', 'kontakt@example.test', ?, ?, ?, ?)
                """, id, title, startsAt, endsAt, createdAt, createdAt);
        return id;
    }

    private UUID insertDonationItem(
            UUID donationId,
            String name,
            String detail,
            String quantity,
            String step,
            String unit,
            OffsetDateTime createdAt) {
        var id = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO jublawoma.donation_item (
                    id, donation_id, name, detail, quantity, step, unit, created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                id,
                donationId,
                name,
                detail,
                new BigDecimal(quantity),
                new BigDecimal(step),
                unit,
                createdAt,
                createdAt);
        return id;
    }

    private void insertCommitment(
            UUID donationId,
            UUID itemId,
            String donationTitle,
            String itemName,
            String itemQuantity,
            String step,
            String unit,
            String quantity) {
        var now = OffsetDateTime.now();
        jdbc.update(
                """
                INSERT INTO jublawoma.donation_commitment (
                    id, donation_id, donation_item_id, donation_title, item_name, item_detail,
                    item_quantity, step, unit, name, phone, quantity, note, submission_id,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, NULL, ?, ?, ?, 'Seed', '+41 79 000 00 00', ?, NULL, NULL, ?, ?)
                """,
                UUID.randomUUID(),
                donationId,
                itemId,
                donationTitle,
                itemName,
                new BigDecimal(itemQuantity),
                new BigDecimal(step),
                unit,
                new BigDecimal(quantity),
                now,
                now);
    }

    private static String body(
            UUID submissionId, UUID donationId, UUID itemId, String quantity, String note, String website) {
        return """
                {
                  "submissionId": "%s",
                  "donationId": "%s",
                  "itemId": "%s",
                  "name": "Anna Muster",
                  "phone": "+41 79 123 45 67",
                  "quantity": "%s",
                  "note": "%s",
                  "website": "%s"
                }
                """.formatted(submissionId, donationId, itemId, quantity, note, website);
    }

    private static String referenceFor(UUID submissionId) throws Exception {
        var digest = MessageDigest.getInstance("SHA-256")
                .digest(submissionId.toString().getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().withUpperCase().formatHex(digest).substring(0, 12);
    }

    private List<QueuedEmailRow> queuedEmails() {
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
