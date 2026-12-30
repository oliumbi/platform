package ch.oliumbi.platform.unclet.reviews;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.oliumbi.platform.unclet.service.UncletIntegrationSupport;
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

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class ReviewSubmissionIntegrationTest {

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
    void reviewIsHiddenAndIdempotent() throws Exception {
        var submissionId = UUID.randomUUID();
        var body = """
                {"submissionId":"%s","stars":5,"name":"Guest","description":"Great catering","website":""}
                """.formatted(submissionId);
        mvc.perform(post("/api/v1/public/unclet/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("accepted"));
        mvc.perform(post("/api/v1/public/unclet/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("accepted"));
        assertThat(jdbc.queryForObject(
                        "select count(*) from unclet.review where submission_id = ?", Integer.class, submissionId))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject(
                        "select visible from unclet.review where submission_id = ?", Boolean.class, submissionId))
                .isFalse();
    }

    @Test
    void honeypotAndInvalidReviewPayloadAreHandled() throws Exception {
        var submissionId = UUID.randomUUID();
        var honeypot = """
                {"submissionId":"%s","stars":5,"name":"Bot","description":"Spam review","website":"spam"}
                """.formatted(submissionId);
        mvc.perform(post("/api/v1/public/unclet/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(honeypot))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("accepted"));
        assertThat(jdbc.queryForObject(
                        "select count(*) from unclet.review where submission_id = ?", Integer.class, submissionId))
                .isZero();

        var invalid = """
                {"submissionId":"%s","stars":0,"name":"","description":"x","website":""}
                """.formatted(UUID.randomUUID());
        mvc.perform(post("/api/v1/public/unclet/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalid))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
    }

    @Test
    void trimsBeforeLengthChecksAndDropsWhitespaceHoneypot() throws Exception {
        var trimmedTooShort = """
                {"submissionId":"%s","stars":5,"name":" A ","description":"     a","website":""}
                """.formatted(UUID.randomUUID());
        mvc.perform(post("/api/v1/public/unclet/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(trimmedTooShort))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        var whitespaceHoneypot = """
                {"submissionId":"%s","stars":5,"name":"Bot","description":"Spam review","website":"   "}
                """.formatted(UUID.randomUUID());
        mvc.perform(post("/api/v1/public/unclet/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(whitespaceHoneypot))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select count(*) from unclet.review", Integer.class))
                .isZero();

        var unknownField = """
                {"submissionId":"%s","stars":5,"name":"Guest","description":"Great catering","website":"","extra":1}
                """.formatted(UUID.randomUUID());
        mvc.perform(post("/api/v1/public/unclet/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unknownField))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        var trimmed = """
                {"submissionId":"%s","stars":5,"name":" Guest ","description":"  Great catering  ","website":""}
                """.formatted(UUID.randomUUID());
        mvc.perform(post("/api/v1/public/unclet/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(trimmed))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select name from unclet.review", String.class))
                .isEqualTo("Guest");
        assertThat(jdbc.queryForObject("select description from unclet.review", String.class))
                .isEqualTo("Great catering");
    }
}
