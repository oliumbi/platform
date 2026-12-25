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
