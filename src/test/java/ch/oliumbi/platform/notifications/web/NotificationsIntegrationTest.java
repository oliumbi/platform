package ch.oliumbi.platform.notifications.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.UUID;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class NotificationsIntegrationTest {

    private static final String PASSWORD = "Password123";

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

    @Autowired
    private PasswordEncoder passwords;

    private MockMvc mvc;

    @BeforeEach
    void clean() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        jdbc.update("DELETE FROM studio.notification");
        jdbc.update("DELETE FROM studio.account_notification");
        jdbc.update("DELETE FROM identity.account WHERE name LIKE 'notify-test%'");
    }

    @Test
    void inboxSummaryAndReadStateAreScopedToVisibleSites() throws Exception {
        var accountId = insertAccount("notify-test-user", "jublawoma.manage");
        var otherSite = UUID.randomUUID();
        var own = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO studio.notification (id, account_id, site, event, entity, title, body, created_at)
                VALUES (?, ?, 'jublawoma', 'jublawoma.donation', 'donation-commitment', 'Title', 'Body', ?)
                """, own, accountId, now);
        jdbc.update("""
                INSERT INTO studio.notification (id, account_id, site, event, entity, title, body, created_at)
                VALUES (?, ?, 'unclet', 'unclet.inquiry', 'inquiry', 'Hidden', 'Body', ?)
                """, otherSite, accountId, now);
        var token = login("notify-test-user");

        mvc.perform(get("/api/v1/account/notifications").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].title").value("Title"));
        mvc.perform(get("/api/v1/account/notifications/summary").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unread").value(1));
        mvc.perform(post("/api/v1/account/notifications/" + own + "/read").header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject(
                        "select read_at is not null from studio.notification where id = ?", Boolean.class, own))
                .isTrue();
        mvc.perform(get("/api/v1/account/notifications/summary").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.unread").value(0));
    }

    @Test
    void preferencesDefaultOnAndCanBeUpdatedAndAdminCanManageOtherAccounts() throws Exception {
        var user = insertAccount("notify-test-user", "jublawoma.manage");
        var admin = insertAccount("notify-test-admin", "studio.admin");
        var userToken = login("notify-test-user");
        var adminToken = login("notify-test-admin");

        mvc.perform(get("/api/v1/account/notification-preferences").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.settings.length()").value(1))
                .andExpect(jsonPath("$.settings[0].event").value("jublawoma.donation"))
                .andExpect(jsonPath("$.settings[0].inApp").value(true))
                .andExpect(jsonPath("$.settings[0].email").value(true));

        mvc.perform(put("/api/v1/account/notification-preferences")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"event\":\"jublawoma.donation\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"))
                .andExpect(jsonPath("$.error.fields[?(@.path == 'inApp')]").exists())
                .andExpect(jsonPath("$.error.fields[?(@.path == 'email')]").exists());

        mvc.perform(put("/api/v1/account/notification-preferences")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":\"" + user
                                + "\",\"event\":\"jublawoma.donation\",\"inApp\":false,\"email\":true}"))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/account/notification-preferences").header("Authorization", "Bearer " + userToken))
                .andExpect(jsonPath("$.settings[0].inApp").value(false));

        mvc.perform(get("/api/v1/account/notification-preferences")
                        .param("accountId", user.toString())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.settings.length()").value(1))
                .andExpect(jsonPath("$.settings[0].inApp").value(false));

        mvc.perform(put("/api/v1/account/notification-preferences")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":\"" + user
                                + "\",\"event\":\"jublawoma.donation\",\"inApp\":true,\"email\":false}"))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/account/notification-preferences")
                        .param("accountId", user.toString())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.settings[0].inApp").value(true))
                .andExpect(jsonPath("$.settings[0].email").value(false));

        mvc.perform(get("/api/v1/account/notification-preferences").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.settings.length()").value(4));

        mvc.perform(put("/api/v1/account/notification-preferences")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":\"" + admin
                                + "\",\"event\":\"jublawoma.donation\",\"inApp\":false,\"email\":false}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));

        mvc.perform(put("/api/v1/account/notification-preferences")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"event\":\"unknown.event\",\"inApp\":true,\"email\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        var missing = UUID.randomUUID();
        mvc.perform(get("/api/v1/account/notification-preferences")
                        .param("accountId", missing.toString())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("identity.not_found"));
        mvc.perform(put("/api/v1/account/notification-preferences")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":\"" + missing
                                + "\",\"event\":\"jublawoma.donation\",\"inApp\":true,\"email\":true}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("identity.not_found"));
    }

    private UUID insertAccount(String name, String permission) {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO identity.account (id, name, email, password_hash, enabled, created_at, updated_at)
                VALUES (?, ?, ?, ?, true, ?, ?)
                """, id, name, name + "@example.test", passwords.encode(PASSWORD), now, now);
        jdbc.update("""
                INSERT INTO identity.account_permission (account_id, permission, created_at, updated_at)
                VALUES (?, ?, ?, ?)
                """, id, permission, now, now);
        return id;
    }

    private String login(String name) throws Exception {
        var result = mvc.perform(post("/api/v1/auth/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        var matcher = Pattern.compile("\"token\"\\s*:\\s*\"([^\"]+)\"")
                .matcher(result.getResponse().getContentAsString());
        if (!matcher.find()) {
            throw new IllegalStateException("No token in response");
        }
        return matcher.group(1);
    }
}
