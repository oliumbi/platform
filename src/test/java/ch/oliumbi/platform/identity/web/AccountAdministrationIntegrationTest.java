package ch.oliumbi.platform.identity.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class AccountAdministrationIntegrationTest {

    private static final String PASSWORD = "Password123";
    private static final String NEW_PASSWORD = "NewPassword456";
    private static final String ADMIN_SET_PASSWORD = "AdminSetPass789";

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
    void cleanIdentity() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        jdbc.update("DELETE FROM identity.account");
    }

    @Test
    void adminCanListCreateUpdateDisableAndDeleteAccounts() throws Exception {
        var adminId = insertAccount("admin", "admin@example.com", true, PASSWORD);
        insertPermission(adminId, "studio.admin");
        var adminToken = login("admin", PASSWORD);

        var created = mvc.perform(post("/api/v1/studio/accounts")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"  New User  \",\"email\":\" New.User@Example.COM \",\"password\":\""
                                + PASSWORD + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("new user"))
                .andExpect(jsonPath("$.email").value("new.user@example.com"))
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.id").isString())
                .andExpect(jsonPath("$.createdAt").isString())
                .andExpect(jsonPath("$.updatedAt").isString())
                .andReturn();
        var accountId = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.id"));

        mvc.perform(get("/api/v1/studio/accounts")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("page", "0")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(2));
        mvc.perform(get("/api/v1/studio/accounts")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("size", "101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.size").value(100));
        mvc.perform(get("/api/v1/studio/accounts")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("sort", "unknownField,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"))
                .andExpect(jsonPath("$.error.fields[0].path").value("unknownField"));

        mvc.perform(get("/api/v1/studio/accounts/" + accountId).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account.id").value(accountId.toString()))
                .andExpect(jsonPath("$.account.name").value("new user"))
                .andExpect(jsonPath("$.permissions").isArray())
                .andExpect(jsonPath("$.permissions").isEmpty());

        var userToken = login("new user", PASSWORD);
        mvc.perform(get("/api/v1/account/profile").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("new user"));

        mvc.perform(put("/api/v1/studio/accounts/" + accountId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                "{\"name\":\"  Updated User \",\"email\":\" UPDATED@EXAMPLE.COM \",\"enabled\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("updated user"))
                .andExpect(jsonPath("$.email").value("updated@example.com"))
                .andExpect(jsonPath("$.enabled").value(false));

        mvc.perform(get("/api/v1/account/profile").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));
        mvc.perform(post("/api/v1/auth/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"updated user\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));

        mvc.perform(put("/api/v1/studio/accounts/" + accountId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"updated user\",\"email\":\"updated@example.com\",\"enabled\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true));

        var restoredToken = login("updated user", PASSWORD);
        mvc.perform(put("/api/v1/studio/accounts/" + accountId + "/permissions")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"permission\":\"studio.editor\"}"))
                .andExpect(status().isNoContent());

        mvc.perform(delete("/api/v1/studio/accounts/" + accountId).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/studio/accounts/" + accountId).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("identity.not_found"));

        mvc.perform(get("/api/v1/account/profile").header("Authorization", "Bearer " + restoredToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));

        assertThat(jdbc.queryForObject(
                        "SELECT COUNT(*) FROM identity.account_permission WHERE account_id = ?",
                        Integer.class,
                        accountId))
                .isZero();
        assertThat(jdbc.queryForObject(
                        "SELECT COUNT(*) FROM identity.account_session WHERE account_id = ?", Integer.class, accountId))
                .isZero();
    }

    @Test
    void adminGrantsAndRevokesPermissions() throws Exception {
        var adminId = insertAccount("admin", "admin@example.com", true, PASSWORD);
        insertPermission(adminId, "studio.admin");
        var targetId = insertAccount("target", "target@example.com", true, PASSWORD);
        var adminToken = login("admin", PASSWORD);
        var targetToken = login("target", PASSWORD);

        mvc.perform(put("/api/v1/studio/accounts/" + targetId + "/permissions")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"permission\":\"  studio.admin  \"}"))
                .andExpect(status().isNoContent());
        mvc.perform(put("/api/v1/studio/accounts/" + targetId + "/permissions")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"permission\":\"studio.admin\"}"))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/studio/accounts/" + targetId).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.permissions.length()").value(1))
                .andExpect(jsonPath("$.permissions[0].permission").value("studio.admin"));
        mvc.perform(get("/api/v1/auth/session").header("Authorization", "Bearer " + targetToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.permissions[0]").value("studio.admin"));
        mvc.perform(get("/api/v1/studio/accounts").header("Authorization", "Bearer " + targetToken))
                .andExpect(status().isOk());

        mvc.perform(delete("/api/v1/studio/accounts/" + targetId + "/permissions")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"permission\":\"studio.admin\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/v1/studio/accounts/" + targetId + "/permissions")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"permission\":\"studio.admin\"}"))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/studio/accounts/" + targetId).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.permissions").isEmpty());
        mvc.perform(get("/api/v1/auth/session").header("Authorization", "Bearer " + targetToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.permissions").isEmpty());
        mvc.perform(get("/api/v1/studio/accounts").header("Authorization", "Bearer " + targetToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));

        mvc.perform(put("/api/v1/studio/accounts/" + UUID.randomUUID() + "/permissions")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"permission\":\"studio.admin\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("identity.not_found"));
    }

    @Test
    void adminCannotDisableDeleteOrDemoteThemselves() throws Exception {
        var adminId = insertAccount("admin", "admin@example.com", true, PASSWORD);
        insertPermission(adminId, "studio.admin");
        var token = login("admin", PASSWORD);

        mvc.perform(put("/api/v1/studio/accounts/" + adminId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"admin\",\"email\":\"admin@example.com\",\"enabled\":false}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        mvc.perform(delete("/api/v1/studio/accounts/" + adminId).header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        mvc.perform(delete("/api/v1/studio/accounts/" + adminId + "/permissions")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"permission\":\"studio.admin\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        assertThat(jdbc.queryForObject("SELECT enabled FROM identity.account WHERE id = ?", Boolean.class, adminId))
                .isTrue();
        assertThat(jdbc.queryForObject(
                        "SELECT count(*) FROM identity.account_permission WHERE account_id = ? AND permission = 'studio.admin'",
                        Integer.class,
                        adminId))
                .isEqualTo(1);
    }

    @Test
    void profileUpdateCannotChangeEnabledAndIsScopedToTheActor() throws Exception {
        insertAccount("alice", "alice@example.com", true, PASSWORD);
        var bobId = insertAccount("bob", "bob@example.com", true, PASSWORD);
        var token = login("alice", PASSWORD);

        mvc.perform(put("/api/v1/account/profile")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"  Alice New \",\"email\":\" ALICE.NEW@EXAMPLE.COM \",\"enabled\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("alice new"))
                .andExpect(jsonPath("$.email").value("alice.new@example.com"))
                .andExpect(jsonPath("$.enabled").value(true));

        assertThat(jdbc.queryForObject("SELECT enabled FROM identity.account WHERE name = 'alice new'", Boolean.class))
                .isTrue();
        assertThat(jdbc.queryForObject("SELECT name FROM identity.account WHERE id = ?", String.class, bobId))
                .isEqualTo("bob");

        mvc.perform(get("/api/v1/account/profile").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("alice new"))
                .andExpect(jsonPath("$.email").value("alice.new@example.com"));

        mvc.perform(put("/api/v1/account/profile")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Alice New\",\"email\":\"bob@example.com\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("identity.conflict"));

        mvc.perform(put("/api/v1/account/profile")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"email\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"))
                .andExpect(jsonPath("$.error.fields[?(@.path == 'name')]").isNotEmpty())
                .andExpect(jsonPath("$.error.fields[?(@.path == 'email')]").isNotEmpty());

        mvc.perform(put("/api/v1/account/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Anon\",\"email\":\"anon@example.com\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));
    }

    @Test
    void passwordChangeValidatesPolicyAndRevokesSessions() throws Exception {
        insertAccount("alice", "alice@example.com", true, PASSWORD);
        var token = login("alice", PASSWORD);

        for (var weak :
                new String[] {"short", "alllowercase1", "ALLUPPERCASE1", "NoDigitsHere", "Aa1" + "x".repeat(70)}) {
            mvc.perform(put("/api/v1/account/password")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"password\":\"" + weak + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("validation.failed"))
                    .andExpect(
                            jsonPath("$.error.fields[?(@.path == 'password')]").isNotEmpty());
        }
        mvc.perform(put("/api/v1/account/password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"Aa1" + "\\u00e4".repeat(36) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"))
                .andExpect(jsonPath("$.error.fields[?(@.path == 'password')]").isNotEmpty());

        mvc.perform(get("/api/v1/account/profile").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mvc.perform(put("/api/v1/account/password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"" + NEW_PASSWORD + "\"}"))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/account/profile").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));
        mvc.perform(post("/api/v1/auth/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"alice\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized());

        var newToken = login("alice", NEW_PASSWORD);

        var adminId = insertAccount("admin", "admin@example.com", true, PASSWORD);
        insertPermission(adminId, "studio.admin");
        var adminToken = login("admin", PASSWORD);
        var aliceId = UUID.fromString(JsonPath.read(
                mvc.perform(get("/api/v1/auth/session").header("Authorization", "Bearer " + newToken))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.id"));

        mvc.perform(put("/api/v1/studio/accounts/" + aliceId + "/password")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"" + ADMIN_SET_PASSWORD + "\"}"))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/account/profile").header("Authorization", "Bearer " + newToken))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"alice\",\"password\":\"" + NEW_PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized());
        login("alice", ADMIN_SET_PASSWORD);
    }

    @Test
    void nonAdminsAreForbiddenFromAdminEndpoints() throws Exception {
        var targetId = insertAccount("target", "target@example.com", true, PASSWORD);
        insertAccount("user", "user@example.com", true, PASSWORD);
        var token = login("user", PASSWORD);

        mvc.perform(get("/api/v1/studio/accounts").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        mvc.perform(get("/api/v1/studio/accounts/" + targetId).header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        mvc.perform(post("/api/v1/studio/accounts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"created\",\"email\":\"created@example.com\",\"password\":\"" + PASSWORD
                                + "\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        mvc.perform(put("/api/v1/studio/accounts/" + targetId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"target\",\"email\":\"target@example.com\",\"enabled\":false}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        mvc.perform(put("/api/v1/studio/accounts/" + targetId + "/password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"" + NEW_PASSWORD + "\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        mvc.perform(delete("/api/v1/studio/accounts/" + targetId).header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        mvc.perform(put("/api/v1/studio/accounts/" + targetId + "/permissions")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"permission\":\"studio.admin\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        mvc.perform(delete("/api/v1/studio/accounts/" + targetId + "/permissions")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"permission\":\"studio.admin\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));

        mvc.perform(get("/api/v1/studio/accounts"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));
    }

    @Test
    void validationConflictAndNotFoundErrors() throws Exception {
        var adminId = insertAccount("admin", "admin@example.com", true, PASSWORD);
        insertPermission(adminId, "studio.admin");
        var adminToken = login("admin", PASSWORD);

        mvc.perform(post("/api/v1/studio/accounts")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"))
                .andExpect(jsonPath("$.error.fields[?(@.path == 'name')]").isNotEmpty())
                .andExpect(jsonPath("$.error.fields[?(@.path == 'email')]").isNotEmpty())
                .andExpect(jsonPath("$.error.fields[?(@.path == 'password')]").isNotEmpty());

        mvc.perform(post("/api/v1/studio/accounts")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"weak\",\"email\":\"weak@example.com\",\"password\":\"weak\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"))
                .andExpect(jsonPath("$.error.fields[?(@.path == 'password')]").isNotEmpty());

        mvc.perform(post("/api/v1/studio/accounts")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"admin\",\"email\":\"other@example.com\",\"password\":\"" + PASSWORD
                                + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("identity.conflict"));
        mvc.perform(post("/api/v1/studio/accounts")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"other\",\"email\":\"admin@example.com\",\"password\":\"" + PASSWORD
                                + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("identity.conflict"));

        var first = createAccount(adminToken, "first", "first@example.com");
        var second = createAccount(adminToken, "second", "second@example.com");

        mvc.perform(put("/api/v1/studio/accounts/" + first)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"second\",\"email\":\"first@example.com\",\"enabled\":true}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("identity.conflict"));
        mvc.perform(put("/api/v1/studio/accounts/" + first)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"first\",\"email\":\"first@example.com\",\"enabled\":true}"))
                .andExpect(status().isOk());

        var missingId = UUID.randomUUID();
        mvc.perform(get("/api/v1/studio/accounts/" + missingId).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("identity.not_found"));
        mvc.perform(put("/api/v1/studio/accounts/" + missingId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"missing\",\"email\":\"missing@example.com\",\"enabled\":true}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("identity.not_found"));
        mvc.perform(delete("/api/v1/studio/accounts/" + missingId).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("identity.not_found"));
        mvc.perform(delete("/api/v1/studio/accounts/" + missingId + "/permissions")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"permission\":\"studio.admin\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("identity.not_found"));

        mvc.perform(put("/api/v1/studio/accounts/" + second + "/permissions")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"permission\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"))
                .andExpect(jsonPath("$.error.fields[?(@.path == 'permission')]").isNotEmpty());
    }

    private UUID createAccount(String token, String name, String email) throws Exception {
        var result = mvc.perform(post("/api/v1/studio/accounts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"email\":\"" + email + "\",\"password\":\"" + PASSWORD
                                + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return UUID.fromString(JsonPath.read(result.getResponse().getContentAsString(), "$.id"));
    }

    private String login(String name, String password) throws Exception {
        var result = mvc.perform(post("/api/v1/auth/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return token(result);
    }

    private UUID insertAccount(String name, String email, boolean enabled, String password) {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO identity.account (id, name, email, password_hash, enabled, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, id, name, email, passwords.encode(password), enabled, now, now);
        return id;
    }

    private void insertPermission(UUID accountId, String permission) {
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO identity.account_permission (account_id, permission, created_at, updated_at)
                VALUES (?, ?, ?, ?)
                """, accountId, permission, now, now);
    }

    private static String token(MvcResult result) throws Exception {
        var body = result.getResponse().getContentAsString();
        var matcher = Pattern.compile("\"token\"\\s*:\\s*\"([^\"]+)\"").matcher(body);
        if (!matcher.find()) {
            throw new IllegalStateException("No token in response: " + body);
        }
        return matcher.group(1);
    }
}
