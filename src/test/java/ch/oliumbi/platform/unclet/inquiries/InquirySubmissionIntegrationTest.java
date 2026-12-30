package ch.oliumbi.platform.unclet.inquiries;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.oliumbi.platform.unclet.service.UncletIntegrationSupport;
import ch.oliumbi.platform.unclet.service.UncletSubmissionService;
import java.time.LocalDate;
import java.time.OffsetDateTime;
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

@SpringBootTest(properties = "messaging.worker.initial-delay-ms=3600000")
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class InquirySubmissionIntegrationTest {

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        UncletIntegrationSupport.configureDatabase(registry);
    }

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @BeforeEach
    void clean() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        UncletIntegrationSupport.clean(jdbc);
    }

    @Test
    void inquiryIsIdempotentAndDispatchesNotificationAndConfirmation() throws Exception {
        var accountId = insertRecipient();
        var submissionId = UUID.randomUUID();
        var date = LocalDate.now().plusDays(5).toString();
        var body = inquiryBody(submissionId, "Test Person", date, "");

        mvc.perform(post("/api/v1/public/unclet/inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("accepted"))
                .andExpect(jsonPath("$.reference").value(UncletSubmissionService.referenceFor(submissionId)));

        assertThat(jdbc.queryForObject(
                        "select count(*) from unclet.inquiry where submission_id = ?", Integer.class, submissionId))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject(
                        "select count(*) from studio.notification where site = 'unclet' and account_id = ?",
                        Integer.class,
                        accountId))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from queue.message where site = 'unclet'", Integer.class))
                .isEqualTo(2);
        assertThat(jdbc.queryForObject(
                        "select html from queue.message where recipient = 'person@example.test'", String.class))
                .contains("Uncle-T", "#11110f", "#b99a5b", "Automatisch versendet von Uncle-T")
                .doesNotContain(".oliumbi");
        assertThat(jdbc.queryForObject(
                        "select html from queue.message where recipient = 'unclet-test@example.test'", String.class))
                .contains("studio", ".oliumbi", "#0c0b0a", "Automatische Benachrichtigung aus Studio.");
        var notification = jdbc.queryForMap("select title, body from studio.notification");
        assertThat(notification.get("title")).isEqualTo("Neue Anfrage von Test Person");
        assertThat(notification.get("body"))
                .isEqualTo("person@example.test \u00b7 +41 79 000 00 00 \u00b7 " + date
                        + " \u00b7 25 G\u00e4ste \u00b7 Please call");
        var adminMessage = jdbc.queryForMap(
                "select subject, text from queue.message where recipient = 'unclet-test@example.test'");
        assertThat(adminMessage.get("subject")).isEqualTo("Neue Anfrage");
        assertThat(adminMessage.get("text"))
                .isEqualTo("Test Person\nperson@example.test\n+41 79 000 00 00\n" + date
                        + "\nHall\n25\nPlease call\n"
                        + UncletSubmissionService.referenceFor(submissionId) + "\n");
        var confirmation =
                jdbc.queryForMap("select subject, text from queue.message where recipient = 'person@example.test'");
        assertThat(confirmation.get("subject")).isEqualTo("Deine Anfrage bei Uncle-T");
        assertThat(confirmation.get("text"))
                .isEqualTo("Danke f\u00fcr deine Anfrage. Wir melden uns pers\u00f6nlich bei dir. Referenz: "
                        + UncletSubmissionService.referenceFor(submissionId) + "\n");

        mvc.perform(post("/api/v1/public/unclet/inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("accepted"));
        assertThat(jdbc.queryForObject(
                        "select count(*) from unclet.inquiry where submission_id = ?", Integer.class, submissionId))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from queue.message where site = 'unclet'", Integer.class))
                .isEqualTo(2);
    }

    @Test
    void honeypotIsAcceptedWithoutWritingRows() throws Exception {
        var submissionId = UUID.randomUUID();
        var honeypot =
                inquiryBody(submissionId, "Bot", LocalDate.now().plusDays(5).toString(), "spam");
        mvc.perform(post("/api/v1/public/unclet/inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(honeypot))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("accepted"));
        assertThat(jdbc.queryForObject(
                        "select count(*) from unclet.inquiry where submission_id = ?", Integer.class, submissionId))
                .isZero();
    }

    @Test
    void pastDateInvalidDateAndInvalidPayloadAreRejected() throws Exception {
        var past = """
                {"submissionId":"%s","name":"Person","email":"person@example.test","phone":"+41",
                 "date":"%s","location":"","guests":2,"note":""}
                """.formatted(UUID.randomUUID(), LocalDate.now().minusDays(1));
        mvc.perform(post("/api/v1/public/unclet/inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(past))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        var malformedDate = past.replace(LocalDate.now().minusDays(1).toString(), "2026-13-40");
        mvc.perform(post("/api/v1/public/unclet/inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(malformedDate))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        var invalid = """
                {"submissionId":"%s","name":"","email":"bad","phone":"","date":"","location":"","guests":0,"note":""}
                """.formatted(UUID.randomUUID());
        mvc.perform(post("/api/v1/public/unclet/inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalid))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
    }

    @Test
    void enforcesLegacyTrimAndPublicContractRules() throws Exception {
        var date = LocalDate.now().plusDays(5).toString();
        var submissionId = UUID.randomUUID();
        var padded = """
                {"submissionId":"%s","name":"  Test Person  ","email":" PERSON@Example.Test ",
                 "phone":" +41 79 000 00 00 ","date":"%s","location":"  Hall  ","guests":25,
                 "note":"  Please call  "}
                """.formatted(submissionId, date);
        mvc.perform(post("/api/v1/public/unclet/inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(padded))
                .andExpect(status().isOk());
        var stored = jdbc.queryForMap(
                "select name, email, phone, location, note from unclet.inquiry where submission_id = ?", submissionId);
        assertThat(stored)
                .containsEntry("name", "Test Person")
                .containsEntry("email", "person@example.test")
                .containsEntry("phone", "+41 79 000 00 00")
                .containsEntry("location", "Hall")
                .containsEntry("note", "Please call");

        var invalidEmail = """
                {"submissionId":"%s","name":"Test Person","email":"a@b",
                 "phone":"+41 79 000 00 00","date":"%s","location":"Hall","guests":25,"note":"x"}
                """.formatted(UUID.randomUUID(), date);
        mvc.perform(post("/api/v1/public/unclet/inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidEmail))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        var shortTrimmed = """
                {"submissionId":"%s","name":" A ","email":"a@b.co",
                 "phone":" 12 ","date":"%s","location":"Hall","guests":25,"note":"x"}
                """.formatted(UUID.randomUUID(), date);
        mvc.perform(post("/api/v1/public/unclet/inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(shortTrimmed))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        var missingDate = """
                {"submissionId":"%s","name":"Test Person","email":"a@b.co",
                 "phone":"+41 79 000 00 00","location":"Hall","guests":25,"note":"x"}
                """.formatted(UUID.randomUUID());
        mvc.perform(post("/api/v1/public/unclet/inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(missingDate))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        var unknownField = """
                {"submissionId":"%s","name":"Test Person","email":"a@b.co",
                 "phone":"+41 79 000 00 00","date":"%s","location":"Hall","guests":25,"note":"x","extra":true}
                """.formatted(UUID.randomUUID(), date);
        mvc.perform(post("/api/v1/public/unclet/inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unknownField))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        var whitespaceHoneypot = """
                {"submissionId":"%s","name":"Test Person","email":"a@b.co",
                 "phone":"+41 79 000 00 00","date":"%s","location":"Hall","guests":25,"note":"x","website":"   "}
                """.formatted(UUID.randomUUID(), date);
        mvc.perform(post("/api/v1/public/unclet/inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(whitespaceHoneypot))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select count(*) from unclet.inquiry", Integer.class))
                .isEqualTo(1);
    }

    private UUID insertRecipient() {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO identity.account (id, name, email, password_hash, enabled, created_at, updated_at)
                VALUES (?, 'unclet-test-recipient', 'unclet-test@example.test', 'x', true, ?, ?)
                """, id, now, now);
        jdbc.update("""
                INSERT INTO identity.account_permission (account_id, permission, created_at, updated_at)
                VALUES (?, 'unclet.manage', ?, ?)
                """, id, now, now);
        return id;
    }

    private static String inquiryBody(UUID submissionId, String name, String date, String website) {
        return """
                {"submissionId":"%s","name":"%s","email":"person@example.test",
                 "phone":"+41 79 000 00 00","date":"%s","location":"Hall","guests":25,
                 "note":"Please call","website":"%s"}
                """.formatted(submissionId, name, date, website);
    }
}
