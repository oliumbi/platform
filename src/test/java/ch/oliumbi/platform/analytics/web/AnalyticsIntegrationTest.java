package ch.oliumbi.platform.analytics.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class AnalyticsIntegrationTest {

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
        jdbc.update("DELETE FROM analytics.view_daily WHERE site = 'jublawoma'");
        jdbc.update("DELETE FROM identity.account WHERE name = 'analytics-test'");
    }

    @Test
    void recordsViewsAndSummarizesTraffic() throws Exception {
        for (int index = 0; index < 3; index++) {
            mvc.perform(post("/api/v1/public/analytics/views")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"site\":\"jublawoma\",\"route\":\"/events\"}"))
                    .andExpect(status().isNoContent());
        }
        mvc.perform(post("/api/v1/public/analytics/views")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"site\":\"jublawoma\",\"route\":\"/stories/\"}"))
                .andExpect(status().isNoContent());

        jdbc.update("""
                INSERT INTO analytics.view_daily (site, day, route, views)
                VALUES ('jublawoma', current_date - 1, '/events', 5)
                """);

        mvc.perform(post("/api/v1/public/analytics/views")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"site\":\"bad\",\"route\":\"/\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/public/analytics/views")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"site\":\"jublawoma\",\"route\":\"/not-a-route\"}"))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject(
                        "SELECT views FROM analytics.view_daily WHERE site = 'jublawoma' AND day = current_date AND route = 'other'",
                        Integer.class))
                .isEqualTo(1);

        mvc.perform(get("/api/v1/studio/traffic").param("site", "jublawoma"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));

        var token = login();
        mvc.perform(get("/api/v1/studio/traffic").param("site", "jublawoma").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.today").value(5))
                .andExpect(jsonPath("$.total").value(10))
                .andExpect(jsonPath("$.days.length()").value(30))
                .andExpect(jsonPath("$.routes[0].route").value("/events"))
                .andExpect(jsonPath("$.routes[0].views").value(8));
    }

    private String login() throws Exception {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO identity.account (id, name, email, password_hash, enabled, created_at, updated_at)
                VALUES (?, 'analytics-test', 'analytics-test@example.test', 'x', true, ?, ?)
                """, id, now, now);
        jdbc.update("""
                INSERT INTO identity.account_permission (account_id, permission, created_at, updated_at)
                VALUES (?, 'jublawoma.manage', ?, ?)
                """, id, now, now);
        // Create a real session token through the public API is not possible with 'x' hash;
        // use the session repository hash by creating a token via a fresh BCrypt hash.
        var passwordEncoder = new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(12);
        jdbc.update(
                "UPDATE identity.account SET password_hash = ? WHERE id = ?",
                passwordEncoder.encode("Password123"),
                id);
        var result = mvc.perform(post("/api/v1/auth/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"analytics-test\",\"password\":\"Password123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        var body = result.getResponse().getContentAsString();
        var matcher = java.util.regex.Pattern.compile("\"token\"\\s*:\\s*\"([^\"]+)\"")
                .matcher(body);
        if (!matcher.find()) {
            throw new IllegalStateException("No token in response: " + body);
        }
        return matcher.group(1);
    }
}
