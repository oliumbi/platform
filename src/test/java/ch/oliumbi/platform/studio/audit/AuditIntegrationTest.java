package ch.oliumbi.platform.studio.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.oliumbi.platform.identity.api.ActorResponse;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(properties = {"messaging.worker.initial-delay-ms=3600000"})
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class AuditIntegrationTest {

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
    private AuditService audits;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private MockMvc mvc;

    @BeforeEach
    void clean() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        jdbc.update("DELETE FROM studio.audit_event");
        jdbc.update("DELETE FROM identity.account WHERE name LIKE 'audit-test%'");
    }

    @Test
    void requiresStudioAdminAndValidSite() throws Exception {
        mvc.perform(get("/api/v1/studio/audit"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));

        insertAccount("audit-test-user", "jublawoma.manage");
        var userToken = login("audit-test-user");
        mvc.perform(get("/api/v1/studio/audit").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));

        insertAccount("audit-test-admin", "studio.admin");
        var adminToken = login("audit-test-admin");
        mvc.perform(get("/api/v1/studio/audit")
                        .param("site", "invalid")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(get("/api/v1/studio/audit").param("site", "").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void recordsListsFiltersAndLimitsNewestFirst() throws Exception {
        var adminId = insertAccount("audit-test-admin", "studio.admin");
        var actor = new ActorResponse(adminId, "audit-test-admin", List.of("studio.admin"));
        var older = OffsetDateTime.now().minusDays(2).truncatedTo(ChronoUnit.SECONDS);
        insertAudit(adminId, "studio", "audit-test-old", "story", "old-1", "Old summary", older);

        audits.record(actor, "studio", "audit-test-create", "account", "entity-1", "First summary");
        audits.record(actor, "jublawoma", "audit-test-update", "story", null, null);

        var token = login("audit-test-admin");
        mvc.perform(get("/api/v1/studio/audit").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").isNotEmpty())
                .andExpect(jsonPath("$[0].createdAt").isNotEmpty())
                .andExpect(jsonPath("$[0].site").value("jublawoma"))
                .andExpect(jsonPath("$[0].actorName").value("audit-test-admin"))
                .andExpect(jsonPath("$[0].action").value("audit-test-update"))
                .andExpect(jsonPath("$[0].entity").value("story"))
                .andExpect(jsonPath("$[0].entityId").value(nullValue()))
                .andExpect(jsonPath("$[0].summary").value(nullValue()))
                .andExpect(jsonPath("$[1].action").value("audit-test-create"))
                .andExpect(jsonPath("$[1].entityId").value("entity-1"))
                .andExpect(jsonPath("$[1].summary").value("First summary"))
                .andExpect(jsonPath("$[2].action").value("audit-test-old"));

        mvc.perform(get("/api/v1/studio/audit").param("site", "studio").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].action").value("audit-test-create"))
                .andExpect(jsonPath("$[1].action").value("audit-test-old"));

        mvc.perform(get("/api/v1/studio/audit").param("limit", "1").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].action").value("audit-test-update"));
    }

    @Test
    void capsLimitAtTwoHundred() throws Exception {
        var adminId = insertAccount("audit-test-admin", "studio.admin");
        var now = OffsetDateTime.now();
        var rows = new ArrayList<Object[]>();
        for (int index = 0; index < 205; index++) {
            rows.add(new Object[] {
                UUID.randomUUID(),
                now.minusSeconds(index),
                "studio",
                adminId,
                "audit-test-actor",
                "audit-test-fill",
                "account",
                "fill-" + index,
                null
            });
        }
        jdbc.batchUpdate("""
                INSERT INTO studio.audit_event (id, created_at, site, actor_id, actor_name, action, entity, entity_id, summary)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, rows);

        var token = login("audit-test-admin");
        mvc.perform(get("/api/v1/studio/audit").param("limit", "500").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(200));
    }

    @Test
    void failedWritesAreSwallowedAndAuditTableIsAppendOnly() throws Exception {
        var adminId = insertAccount("audit-test-admin", "studio.admin");
        var actor = new ActorResponse(adminId, "audit-test-admin", List.of("studio.admin"));

        assertThat(jdbc.queryForObject(
                        "SELECT has_table_privilege('studio', 'studio.audit_event', 'SELECT')", Boolean.class))
                .isTrue();
        assertThat(jdbc.queryForObject(
                        "SELECT has_table_privilege('studio', 'studio.audit_event', 'INSERT')", Boolean.class))
                .isTrue();
        assertThat(jdbc.queryForObject(
                        "SELECT has_table_privilege('studio', 'studio.audit_event', 'UPDATE')", Boolean.class))
                .isFalse();
        assertThat(jdbc.queryForObject(
                        "SELECT has_table_privilege('studio', 'studio.audit_event', 'DELETE')", Boolean.class))
                .isFalse();

        assertThatCode(() -> audits.record(
                        new ActorResponse(adminId, null, List.of("studio.admin")),
                        null,
                        "audit-test-fail",
                        "account",
                        null,
                        null))
                .doesNotThrowAnyException();
        assertThatCode(() -> audits.record(actor, "bogus", "audit-test-invalid-scope", "account", null, null))
                .doesNotThrowAnyException();
        assertThatCode(() -> audits.record(null, "studio", "audit-test-null-actor", "account", null, null))
                .doesNotThrowAnyException();
        assertThat(count("SELECT count(*) FROM studio.audit_event WHERE action LIKE 'audit-test-fail%' "
                        + "OR action = 'audit-test-invalid-scope' OR action = 'audit-test-null-actor'"))
                .isZero();

        var transactions = new TransactionTemplate(transactionManager);
        var firstId = UUID.randomUUID();
        var secondId = UUID.randomUUID();
        transactions.executeWithoutResult(status -> {
            insertRawAccount(firstId, "audit-test-outer-1");
            audits.record(
                    new ActorResponse(adminId, null, List.of("studio.admin")),
                    null,
                    "audit-test-inner-fail",
                    "account",
                    null,
                    null);
            insertRawAccount(secondId, "audit-test-outer-2");
        });
        assertThat(count("SELECT count(*) FROM identity.account WHERE id IN ('" + firstId + "', '" + secondId + "')"))
                .isEqualTo(2);
        assertThat(count("SELECT count(*) FROM studio.audit_event WHERE action = 'audit-test-inner-fail'"))
                .isZero();

        audits.record(actor, null, "audit-test-after-failure", "account", null, null);
        var row = jdbc.queryForMap("""
                SELECT site, actor_id, actor_name, entity, entity_id, summary
                FROM studio.audit_event WHERE action = 'audit-test-after-failure'
                """);
        assertThat(row.get("site")).isNull();
        assertThat(row.get("actor_id")).isEqualTo(adminId);
        assertThat(row.get("actor_name")).isEqualTo("audit-test-admin");
        assertThat(row.get("entity")).isEqualTo("account");
        assertThat(row.get("entity_id")).isNull();
        assertThat(row.get("summary")).isNull();
    }

    private UUID insertAccount(String name, String permission) {
        var id = UUID.randomUUID();
        insertRawAccount(id, name);
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO identity.account_permission (account_id, permission, created_at, updated_at)
                VALUES (?, ?, ?, ?)
                """, id, permission, now, now);
        return id;
    }

    private void insertRawAccount(UUID id, String name) {
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO identity.account (id, name, email, password_hash, enabled, created_at, updated_at)
                VALUES (?, ?, ?, ?, true, ?, ?)
                """, id, name, name + "@example.test", passwords.encode(PASSWORD), now, now);
    }

    private UUID insertAudit(
            UUID actorId,
            String site,
            String action,
            String entity,
            String entityId,
            String summary,
            OffsetDateTime createdAt) {
        var id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO studio.audit_event (id, created_at, site, actor_id, actor_name, action, entity, entity_id, summary)
                VALUES (?, ?, ?, ?, 'audit-test-actor', ?, ?, ?, ?)
                """, id, createdAt, site, actorId, action, entity, entityId, summary);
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

    private int count(String sql) {
        var value = jdbc.queryForObject(sql, Integer.class);
        return value == null ? 0 : value;
    }
}
