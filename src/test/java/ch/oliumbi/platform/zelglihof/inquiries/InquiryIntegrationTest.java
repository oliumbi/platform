package ch.oliumbi.platform.zelglihof.inquiries;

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
        properties = {
            "ZELGLIHOF_REQUESTS_EMAIL=inbox@zelglihof.test",
            "MESSAGING_SENDER_EMAIL=sender@zelglihof.test",
            "ZELGLIHOF_PUBLIC_URL=https://zelglihof.test",
            "messaging.worker.initial-delay-ms=3600000"
        })
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class InquiryIntegrationTest {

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
    void clean() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        jdbc.update("DELETE FROM studio.notification");
        jdbc.update("DELETE FROM queue.message");
        jdbc.update("DELETE FROM studio.account_notification");
        jdbc.update("DELETE FROM identity.account");
        jdbc.update("DELETE FROM zelglihof.inquiry");
    }

    @Test
    void inquiryIsIdempotentAndDispatchesNotificationAndQueuedEmail() throws Exception {
        insertRecipient("team@example.test");
        var submissionId = UUID.randomUUID();
        var reference = referenceFor(submissionId);
        var body = body(
                submissionId, "Anna Muster", "ANNA@Example.Test", "hofladen", "Wir hätten gerne einen Korb Eier.", "");

        mvc.perform(post("/api/v1/public/zelglihof/inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("accepted"))
                .andExpect(jsonPath("$.reference").value(reference));

        assertThat(reference).hasSize(12).matches("[0-9A-F]{12}");
        var inquiry = jdbc.queryForMap("""
                SELECT id, status, subject, name, phone, email, message, submission_id
                FROM zelglihof.inquiry WHERE submission_id = ?
                """, submissionId);
        var inquiryId = (UUID) inquiry.get("id");
        assertThat(inquiry.get("status")).isEqualTo("new");
        assertThat(inquiry.get("subject")).isEqualTo("hofladen");
        assertThat(inquiry.get("name")).isEqualTo("Anna Muster");
        assertThat(inquiry.get("phone")).isEqualTo("+41 79 123 45 67");
        assertThat(inquiry.get("email")).isEqualTo("anna@example.test");
        assertThat(inquiry.get("message")).isEqualTo("Wir hätten gerne einen Korb Eier.");

        var notification = jdbc.queryForMap("""
                SELECT site, event, entity, entity_id, title, body
                FROM studio.notification
                """);
        assertThat(notification.get("site")).isEqualTo("zelglihof");
        assertThat(notification.get("event")).isEqualTo("zelglihof.inquiry");
        assertThat(notification.get("entity")).isEqualTo("inquiry");
        assertThat(notification.get("entity_id")).isEqualTo(inquiryId);
        assertThat((String) notification.get("title")).isEqualTo("Neue Anfrage von Anna Muster");
        assertThat((String) notification.get("body")).isEqualTo("Hofladen \u00b7 Wir hätten gerne einen Korb Eier.");

        var queue = jdbc.queryForMap("""
                SELECT recipient, reply_to, sender, subject, text, html, mailbox, correlation_id, list_unsubscribe
                FROM queue.message
                """);
        assertThat(queue.get("recipient")).isEqualTo("team@example.test");
        assertThat(queue.get("reply_to")).isEqualTo("anna@example.test");
        assertThat(queue.get("sender")).isEqualTo("sender@zelglihof.test");
        assertThat(queue.get("subject")).isEqualTo("Neue Hofanfrage");
        assertThat(queue.get("mailbox")).isEqualTo("default");
        assertThat(queue.get("correlation_id")).isNull();
        assertThat(queue.get("list_unsubscribe")).isNull();
        assertThat((String) queue.get("text"))
                .contains("Name: Anna Muster")
                .contains("E-Mail: anna@example.test")
                .contains("Telefon: +41 79 123 45 67")
                .contains("Anliegen: Hofladen")
                .contains("Wir hätten gerne einen Korb Eier.")
                .contains("Referenz: " + reference);
        assertThat((String) queue.get("html"))
                .contains("studio", ".oliumbi", "background:#0c0b0a", "Automatische Benachrichtigung aus Studio.");

        // Replay with changed content still reports the original outcome and writes nothing.
        mvc.perform(post("/api/v1/public/zelglihof/inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(
                                submissionId,
                                "Andere Person",
                                "other@example.test",
                                "hof",
                                "Andere Nachricht mit genug Zeichen.",
                                "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("accepted"))
                .andExpect(jsonPath("$.reference").value(reference));

        assertThat(count("SELECT count(*) FROM zelglihof.inquiry")).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM studio.notification")).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM queue.message")).isEqualTo(1);
    }

    @Test
    void inquiryWithBlankEmailStoresNullAndHasNoReplyTo() throws Exception {
        insertRecipient("team@example.test");
        var submissionId = UUID.randomUUID();
        mvc.perform(post("/api/v1/public/zelglihof/inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(submissionId, "Anna Muster", "", "other", "Nachricht mit genug Zeichen.", "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("accepted"));

        assertThat(jdbc.queryForObject(
                        "SELECT email FROM zelglihof.inquiry WHERE submission_id = ?", String.class, submissionId))
                .isNull();
        var queue = jdbc.queryForMap("SELECT reply_to, text FROM queue.message");
        assertThat(queue.get("reply_to")).isNull();
        assertThat((String) queue.get("text")).contains("E-Mail: \u2014").contains("Anliegen: Allgemein");
    }

    @Test
    void honeypotReturnsAcceptedShapeWithoutWrites() throws Exception {
        insertRecipient("team@example.test");
        var submissionId = UUID.randomUUID();

        mvc.perform(post("/api/v1/public/zelglihof/inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(
                                submissionId,
                                "Bot",
                                "bot@example.test",
                                "reservation",
                                "Spam Nachricht mit genug Zeichen.",
                                "https://spam.test")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("accepted"))
                .andExpect(jsonPath("$.reference").value(referenceFor(submissionId)));

        assertThat(count("SELECT count(*) FROM zelglihof.inquiry")).isZero();
        assertThat(count("SELECT count(*) FROM studio.notification")).isZero();
        assertThat(count("SELECT count(*) FROM queue.message")).isZero();
    }

    @Test
    void rejectsInvalidInquiryPayload() throws Exception {
        var submissionId = UUID.randomUUID();
        mvc.perform(post("/api/v1/public/zelglihof/inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(submissionId, "Anna Muster", "not-an-email", "hofladen", "zu kurz", "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"))
                .andExpect(jsonPath("$.error.fields").isArray());

        mvc.perform(post("/api/v1/public/zelglihof/inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(
                                UUID.randomUUID(),
                                "Anna Muster",
                                "anna@example.test",
                                "unknown",
                                "Nachricht mit genug Zeichen.",
                                "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        assertThat(count("SELECT count(*) FROM zelglihof.inquiry")).isZero();
    }

    @Test
    void enforcesLegacyEmailEnumTrimAndStrictFields() throws Exception {
        var invalidEmailCases = new String[] {"   ", "a@b"};
        for (var email : invalidEmailCases) {
            mvc.perform(post("/api/v1/public/zelglihof/inquiries")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body(
                                    UUID.randomUUID(),
                                    "Anna Muster",
                                    email,
                                    "hofladen",
                                    "Nachricht mit genug Zeichen.",
                                    "")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("validation.failed"));
        }
        mvc.perform(post("/api/v1/public/zelglihof/inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(
                                UUID.randomUUID(),
                                "Anna Muster",
                                "anna@example.test",
                                " Hofladen ",
                                "Nachricht mit genug Zeichen.",
                                "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/public/zelglihof/inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"submissionId":"%s","name":"Anna Muster","phone":"+41 79 123 45 67",
                                 "subject":"hofladen","message":"Nachricht mit genug Zeichen."}
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/public/zelglihof/inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"submissionId":"%s","name":"Anna Muster","email":"anna@example.test",
                                 "phone":"+41 79 123 45 67","subject":"hofladen",
                                 "message":"Nachricht mit genug Zeichen.","website":"","extra":true}
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        insertRecipient("team@example.test");
        var honeypotSubmission = UUID.randomUUID();
        mvc.perform(post("/api/v1/public/zelglihof/inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(
                                honeypotSubmission,
                                "Bot",
                                "bot@example.test",
                                "hofladen",
                                "Nachricht mit genug Zeichen.",
                                "   ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("accepted"));
        assertThat(count("SELECT count(*) FROM zelglihof.inquiry")).isZero();
        assertThat(count("SELECT count(*) FROM queue.message")).isZero();

        var submissionId = UUID.randomUUID();
        mvc.perform(post("/api/v1/public/zelglihof/inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(
                                submissionId,
                                "  Anna Muster  ",
                                " ANNA@Example.Test ",
                                "hofladen",
                                "  Nachricht mit genug Zeichen.  ",
                                "")))
                .andExpect(status().isOk());
        var stored = jdbc.queryForMap(
                "SELECT name, email, subject, message FROM zelglihof.inquiry WHERE submission_id = ?", submissionId);
        assertThat(stored)
                .containsEntry("name", "Anna Muster")
                .containsEntry("email", "anna@example.test")
                .containsEntry("subject", "hofladen")
                .containsEntry("message", "Nachricht mit genug Zeichen.");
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

    private static String body(
            UUID submissionId, String name, String email, String subject, String message, String website) {
        return """
                {
                  "submissionId": "%s",
                  "name": "%s",
                  "email": "%s",
                  "phone": "+41 79 123 45 67",
                  "subject": "%s",
                  "message": "%s",
                  "website": "%s"
                }
                """.formatted(submissionId, name, email, subject, message, website);
    }

    private static String referenceFor(UUID submissionId) {
        try {
            var digest = MessageDigest.getInstance("SHA-256")
                    .digest(submissionId.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().withUpperCase().formatHex(digest).substring(0, 12);
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}
