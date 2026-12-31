package ch.oliumbi.platform.identity.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.oliumbi.platform.identity.data.AccountRepository;
import ch.oliumbi.platform.identity.data.AccountSessionEntity;
import ch.oliumbi.platform.identity.data.AccountSessionRepository;
import ch.oliumbi.platform.identity.security.TokenService;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class SessionIntegrationTest {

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

    @Autowired
    private AccountRepository accounts;

    @Autowired
    private AccountSessionRepository sessions;

    @Autowired
    private TokenService tokens;

    @Autowired
    private PlatformTransactionManager transactions;

    private MockMvc mvc;

    @BeforeEach
    void cleanIdentity() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        jdbc.update("DELETE FROM identity.account");
    }

    @Test
    void loginValidateLogoutAndRevocation() throws Exception {
        var accountId = insertAccount("admin", true);
        insertPermission(accountId, "studio.admin");

        var login = mvc.perform(post("/api/v1/auth/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\" Admin \",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isString())
                .andExpect(jsonPath("$.expiresAt").isString())
                .andExpect(jsonPath("$.actor.id").value(accountId.toString()))
                .andExpect(jsonPath("$.actor.permissions[0]").value("studio.admin"))
                .andReturn();
        var token = token(login);

        mvc.perform(get("/api/v1/auth/session").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("admin"))
                .andExpect(jsonPath("$.permissions[0]").value("studio.admin"));
        mvc.perform(get("/api/v1/auth/session").header("Authorization", "bEaReR " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("admin"));

        insertPermission(accountId, "jublawoma.manage");
        mvc.perform(get("/api/v1/auth/session").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.permissions.length()").value(2));

        mvc.perform(delete("/api/v1/auth/session").header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/auth/session").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));

        mvc.perform(delete("/api/v1/auth/session").header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
    }

    @Test
    void rejectsUnknownDisabledAndWrongPasswordAccounts() throws Exception {
        insertAccount("disabled", false);
        insertAccount("admin", true);

        mvc.perform(post("/api/v1/auth/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"admin\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));

        mvc.perform(post("/api/v1/auth/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"missing\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));

        mvc.perform(post("/api/v1/auth/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"disabled\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));
    }

    @Test
    void loginAndTokenInputsStayWithinLegacyBounds() throws Exception {
        mvc.perform(post("/api/v1/auth/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + "n".repeat(256) + "\",\"password\":\"Password123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/auth/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"admin\",\"password\":\"" + "p".repeat(73) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(get("/api/v1/auth/session").header("Authorization", "Bearer " + "t".repeat(65)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));
        mvc.perform(delete("/api/v1/auth/session").header("Authorization", "Bearer " + "t".repeat(65)))
                .andExpect(status().isNoContent());
    }

    @Test
    void sessionValidityDoesNotWriteStaleColumnsAndLoginLocksTheAccountRow() throws Exception {
        assertThat(AccountSessionEntity.class.isAnnotationPresent(org.hibernate.annotations.DynamicUpdate.class))
                .isTrue();
        var method = AccountRepository.class.getMethod("findByNameAndEnabledTrue", String.class);
        var lock = method.getAnnotation(org.springframework.data.jpa.repository.Lock.class);
        assertThat(lock).isNotNull();
        assertThat(lock.value()).isEqualTo(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
    }

    @Test
    void staleSessionUpdateDoesNotResurrectConcurrentlyRevokedSession() throws Exception {
        insertAccount("race", true);
        var token = "race-token-" + UUID.randomUUID();
        var tokenHash = tokens.hash(token);
        var now = Instant.now();
        jdbc.update(
                """
                INSERT INTO identity.account_session
                    (id, account_id, token_hash, expires_at, last_seen_at, created_at, updated_at)
                SELECT ?, id, ?, ?, ?, ?, ?
                FROM identity.account WHERE name = ?
                """,
                UUID.randomUUID(),
                tokenHash,
                OffsetDateTime.ofInstant(now.plusSeconds(3600), ZoneOffset.UTC),
                OffsetDateTime.ofInstant(now.minusSeconds(600), ZoneOffset.UTC),
                OffsetDateTime.ofInstant(now.minusSeconds(600), ZoneOffset.UTC),
                OffsetDateTime.ofInstant(now.minusSeconds(600), ZoneOffset.UTC),
                "race");

        var transactionsTemplate = new TransactionTemplate(transactions);
        var executor = Executors.newSingleThreadExecutor();
        try {
            transactionsTemplate.executeWithoutResult(status -> {
                var session =
                        sessions.findValidSession(tokenHash, Instant.now()).orElseThrow();
                // Mirrors SessionService.validate(): the entity is loaded before a
                // concurrent revoke commits, then only last_seen_at is written.
                session.setLastSeenAt(Instant.now());

                var revoked = executor.submit(() -> new TransactionTemplate(transactions).executeWithoutResult(tx -> {
                    var updated = sessions.revokeByTokenHash(tokenHash, Instant.now());
                    if (updated != 1) {
                        throw new IllegalStateException("expected one concurrently revoked session");
                    }
                }));
                try {
                    revoked.get(10, TimeUnit.SECONDS);
                } catch (Exception exception) {
                    throw new IllegalStateException("concurrent revoke failed", exception);
                }
            });
        } finally {
            executor.shutdownNow();
        }

        assertThat(jdbc.queryForObject(
                        "SELECT revoked_at FROM identity.account_session WHERE token_hash = ?",
                        OffsetDateTime.class,
                        tokenHash))
                .isNotNull();
    }

    @Test
    void loginRowLockSerializesConcurrentAccountLookups() throws Exception {
        insertAccount("locked", true);
        var locked = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> new TransactionTemplate(transactions).executeWithoutResult(status -> {
                accounts.findByNameAndEnabledTrue("locked").orElseThrow();
                locked.countDown();
                try {
                    if (!release.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("timed out holding the account row lock");
                    }
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("interrupted while holding the account row lock", exception);
                }
            }));
            assertThat(locked.await(10, TimeUnit.SECONDS)).isTrue();

            var second = executor.submit(() -> new TransactionTemplate(transactions).executeWithoutResult(status -> {
                accounts.findByNameAndEnabledTrue("locked").orElseThrow();
            }));
            Thread.sleep(300);
            assertThat(second.isDone())
                    .as("second login lookup must wait for the account row lock")
                    .isFalse();

            release.countDown();
            first.get(10, TimeUnit.SECONDS);
            second.get(10, TimeUnit.SECONDS);
        } finally {
            release.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void rejectsMissingTokenAndBlankLogin() throws Exception {
        mvc.perform(get("/api/v1/auth/session"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));

        mvc.perform(post("/api/v1/auth/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
    }

    private UUID insertAccount(String name, boolean enabled) {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO identity.account (id, name, email, password_hash, enabled, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, id, name, name + "@example.test", passwords.encode(PASSWORD), enabled, now, now);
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
