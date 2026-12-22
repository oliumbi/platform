package ch.oliumbi.platform.unclet.api;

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
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class UncletSubmissionIntegrationTest {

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
        jdbc.update("DELETE FROM unclet.inquiry");
        jdbc.update("DELETE FROM unclet.review");
        jdbc.update("DELETE FROM studio.notification WHERE site = 'unclet'");
        jdbc.update("DELETE FROM queue.message WHERE site = 'unclet'");
        jdbc.update("DELETE FROM studio.account_notification WHERE event = 'unclet.inquiry'");
        jdbc.update("DELETE FROM identity.account WHERE name LIKE 'unclet-test%'");
    }

    @Test
    void inquiryIsIdempotentAndDispatchesNotificationAndConfirmation() throws Exception {
        var accountId = insertRecipient();
        var submissionId = UUID.randomUUID();
        var date = LocalDate.now().plusDays(5).toString();
        var body = """
                {"submissionId":"%s","name":"Test Person","email":"person@example.test",
                 "phone":"+41 79 000 00 00","date":"%s","location":"Hall","guests":25,
                 "note":"Please call","website":""}
                """.formatted(submissionId, date);

        mvc.perform(post("/api/v1/public/unclet/inquiries").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("accepted"))
                .andExpect(jsonPath("$.reference").value(UncletSubmissionService.referenceFor(submissionId)));

        assertThat(jdbc.queryForObject("select count(*) from unclet.inquiry where submission_id = ?", Integer.class, submissionId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from studio.notification where site = 'unclet' and account_id = ?", Integer.class, accountId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from queue.message where site = 'unclet'", Integer.class)).isEqualTo(2);

        mvc.perform(post("/api/v1/public/unclet/inquiries").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("accepted"));
        assertThat(jdbc.queryForObject("select count(*) from unclet.inquiry where submission_id = ?", Integer.class, submissionId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from queue.message where site = 'unclet'", Integer.class)).isEqualTo(2);
    }

    @Test
    void honeypotAndPastDateAndValidationAreHandled() throws Exception {
        var submissionId = UUID.randomUUID();
        var honeypot = """
                {"submissionId":"%s","name":"Bot","email":"bot@example.test","phone":"+41","date":"","location":"","guests":2,"note":"","website":"spam"}
                """.formatted(submissionId);
        mvc.perform(post("/api/v1/public/unclet/inquiries").contentType(MediaType.APPLICATION_JSON).content(honeypot))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("accepted"));
        assertThat(jdbc.queryForObject("select count(*) from unclet.inquiry where submission_id = ?", Integer.class, submissionId)).isZero();

        var past = """
                {"submissionId":"%s","name":"Person","email":"person@example.test","phone":"+41","date":"%s","location":"","guests":2,"note":""}
                """.formatted(UUID.randomUUID(), LocalDate.now().minusDays(1));
        mvc.perform(post("/api/v1/public/unclet/inquiries").contentType(MediaType.APPLICATION_JSON).content(past))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        var invalid = """
                {"submissionId":"%s","name":"","email":"bad","phone":"","date":"","location":"","guests":0,"note":""}
                """.formatted(UUID.randomUUID());
        mvc.perform(post("/api/v1/public/unclet/inquiries").contentType(MediaType.APPLICATION_JSON).content(invalid))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
    }

    @Test
    void reviewIsHiddenAndIdempotent() throws Exception {
        var submissionId = UUID.randomUUID();
        var body = """
                {"submissionId":"%s","stars":5,"name":"Guest","description":"Great catering","website":""}
                """.formatted(submissionId);
        mvc.perform(post("/api/v1/public/unclet/reviews").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("accepted"));
        mvc.perform(post("/api/v1/public/unclet/reviews").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select count(*) from unclet.review where submission_id = ?", Integer.class, submissionId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select visible from unclet.review where submission_id = ?", Boolean.class, submissionId)).isFalse();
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
}
