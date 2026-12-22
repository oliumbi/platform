package ch.oliumbi.platform.studio.web;

import ch.oliumbi.platform.identity.api.SessionCreateRequest;
import ch.oliumbi.platform.identity.api.SessionService;
import com.jayway.jsonpath.JsonPath;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockPart;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "messaging.worker.initial-delay-ms=3600000"
})
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class AuditWiringIntegrationTest {

    private static final String PASSWORD = "Password123";
    private static final String ACTOR = "audit-wire-admin";
    private static final Path STORAGE = createStorage();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("PLATFORM_TEST_JDBC_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("PLATFORM_TEST_DATABASE_USER"));
        registry.add("spring.datasource.password", () -> System.getenv("PLATFORM_TEST_DATABASE_PASSWORD"));
        registry.add("assets.storage-root", () -> STORAGE.toString());
    }

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private PasswordEncoder passwords;

    @Autowired
    private SessionService sessions;

    private MockMvc mvc;

    @BeforeEach
    void clean() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        jdbc.update("DELETE FROM studio.audit_event");
        jdbc.update("DELETE FROM studio.notification");
        jdbc.update("DELETE FROM queue.message");
        jdbc.update("DELETE FROM studio.account_notification");
        jdbc.update("DELETE FROM identity.account");
        jdbc.update("DELETE FROM assets.image_variant");
        jdbc.update("DELETE FROM assets.image");
        jdbc.update("DELETE FROM assets.document");
        jdbc.update("DELETE FROM jublawoma.document_slot");
        jdbc.update("DELETE FROM jublawoma.story_image");
        jdbc.update("DELETE FROM jublawoma.story");
        jdbc.update("DELETE FROM jublawoma.promotion");
        jdbc.update("DELETE FROM jublawoma.event");
        jdbc.update("DELETE FROM jublawoma.member");
        jdbc.update("DELETE FROM jublawoma.donation_commitment");
        jdbc.update("DELETE FROM jublawoma.donation_item");
        jdbc.update("DELETE FROM jublawoma.donation");
        jdbc.update("DELETE FROM unclet.showcase_image");
        jdbc.update("DELETE FROM unclet.showcase");
        jdbc.update("DELETE FROM unclet.review");
        jdbc.update("DELETE FROM unclet.inquiry");
        jdbc.update("DELETE FROM zelglihof.product_reservation");
        jdbc.update("DELETE FROM zelglihof.product_variant");
        jdbc.update("DELETE FROM zelglihof.product");
        jdbc.update("DELETE FROM zelglihof.article_image");
        jdbc.update("DELETE FROM zelglihof.article");
        jdbc.update("DELETE FROM zelglihof.promotion");
        jdbc.update("DELETE FROM zelglihof.inquiry");
        jdbc.update("DELETE FROM zelglihof.subscriber");
        jdbc.update("DELETE FROM zelglihof.campaign");
    }

    @Test
    void identityAccountMutationsAreAuditedAndFailedMutationWritesNoRow() throws Exception {
        var adminToken = token();
        var created = mvc.perform(post("/api/v1/studio/accounts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"wire target","email":"wire.target@example.test","password":"%s"}
                                """.formatted(PASSWORD)))
                .andExpect(status().isCreated())
                .andReturn();
        var accountId = (String) JsonPath.read(created.getResponse().getContentAsString(), "$.id");
        assertAudit("studio", "account.create", "account", accountId, ACTOR, "wire target");

        var beforeFailed = auditCount();
        mvc.perform(post("/api/v1/studio/accounts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"wire target","email":"other@example.test","password":"%s"}
                                """.formatted(PASSWORD)))
                .andExpect(status().isConflict());
        assertThat(auditCount()).isEqualTo(beforeFailed);

        mvc.perform(put("/api/v1/studio/accounts/" + accountId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"wire target","email":"wire.target@example.test","enabled":false}
                                """))
                .andExpect(status().isOk());
        assertAudit("studio", "account.update", "account", accountId, ACTOR, "disabled");

        mvc.perform(put("/api/v1/studio/accounts/" + accountId + "/password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"password":"NewPassword456"}
                                """))
                .andExpect(status().isNoContent());
        assertAudit("studio", "account.password", "account", accountId, ACTOR, null);

        mvc.perform(put("/api/v1/studio/accounts/" + accountId + "/permissions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"permission":"zelglihof.manage"}
                                """))
                .andExpect(status().isNoContent());
        assertAudit("studio", "permission.grant", "account", accountId, ACTOR, "zelglihof.manage");

        mvc.perform(delete("/api/v1/studio/accounts/" + accountId + "/permissions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"permission":"zelglihof.manage"}
                                """))
                .andExpect(status().isNoContent());
        assertAudit("studio", "permission.revoke", "account", accountId, ACTOR, "zelglihof.manage");

        mvc.perform(delete("/api/v1/studio/accounts/" + accountId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNoContent());
        assertAudit("studio", "account.delete", "account", accountId, ACTOR, null);
    }

    @Test
    void assetMutationsAreAuditedAndFailedMutationWritesNoRow() throws Exception {
        var adminToken = token();
        var upload = mvc.perform(multipart(HttpMethod.POST, "/api/v1/studio/assets/images")
                        .file(new MockMultipartFile("file", "photo.jpg", MediaType.IMAGE_JPEG_VALUE, jpeg()))
                        .part(jsonPart("metadata", "{\"visible\":true,\"alt\":\"Old alt\"}"))
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isCreated())
                .andReturn();
        var imageId = (String) JsonPath.read(upload.getResponse().getContentAsString(), "$.image.id");
        assertAudit("jublawoma", "asset.upload", "image", imageId, ACTOR, null);

        mvc.perform(patch("/api/v1/studio/assets/images/" + imageId + "/visibility")
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"visible\":false}"))
                .andExpect(status().isOk());
        assertAudit("jublawoma", "asset.visibility", "image", imageId, ACTOR, "private");

        mvc.perform(patch("/api/v1/studio/assets/images/" + imageId)
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"alt\":\"Abendlicht\"}"))
                .andExpect(status().isOk());
        assertAudit("jublawoma", "asset.alt", "image", imageId, ACTOR, "Abendlicht");

        mvc.perform(delete("/api/v1/studio/assets/images/" + imageId)
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNoContent());
        assertAudit("jublawoma", "asset.delete", "image", imageId, ACTOR, null);

        var beforeFailed = auditCount();
        mvc.perform(delete("/api/v1/studio/assets/images/" + UUID.randomUUID())
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound());
        assertThat(auditCount()).isEqualTo(beforeFailed);
    }

    @Test
    void siteAdminMutationsAreAuditedWithTsActionNames() throws Exception {
        var adminToken = token();
        var now = OffsetDateTime.now();

        var promotion = mvc.perform(post("/api/v1/studio/jublawoma/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title":"Wire Promo",
                                  "description":"Description",
                                  "link":"/wire",
                                  "imageId":null,
                                  "startsAt":"%s",
                                  "endsAt":"%s"
                                }
                                """.formatted(now.minusHours(1), now.plusHours(1))))
                .andExpect(status().isCreated())
                .andReturn();
        var promotionId = (String) JsonPath.read(promotion.getResponse().getContentAsString(), "$.id");
        assertAudit("jublawoma", "promotion.create", "promotion", promotionId, ACTOR, null);

        var showcase = mvc.perform(post("/api/v1/studio/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "slug":"wire-showcase",
                                  "title":"Wire Showcase",
                                  "location":"Zurich",
                                  "guestCount":10,
                                  "imageId":null,
                                  "published":false,
                                  "publishedOn":null,
                                  "body":"Body"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        var showcaseId = (String) JsonPath.read(showcase.getResponse().getContentAsString(), "$.id");
        assertAudit("unclet", "showcase.create", "showcase", showcaseId, ACTOR, null);

        var product = mvc.perform(post("/api/v1/studio/zelglihof/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name":"Wire Box",
                                  "description":"Description",
                                  "body":"Body",
                                  "imageId":null,
                                  "visible":true,
                                  "reservable":true,
                                  "startsAt":null,
                                  "endsAt":null
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        var productId = (String) JsonPath.read(product.getResponse().getContentAsString(), "$.id");
        var productUpdatedAt = (String) JsonPath.read(product.getResponse().getContentAsString(), "$.updatedAt");
        assertAudit("zelglihof", "product.create", "product", productId, ACTOR, null);

        mvc.perform(post("/api/v1/studio/zelglihof/products/" + productId + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"updatedAt\":\"" + productUpdatedAt + "\"}"))
                .andExpect(status().isOk());
        assertAudit("zelglihof", "product.archive", "product", productId, ACTOR, null);

        var beforeFailed = auditCount();
        mvc.perform(post("/api/v1/studio/zelglihof/products/" + productId + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"updatedAt\":\"" + productUpdatedAt + "\"}"))
                .andExpect(status().isConflict());
        assertThat(auditCount()).isEqualTo(beforeFailed);
    }

    private void assertAudit(String site, String action, String entity, String entityId,
                             String actorName, String summary) {
        var rows = jdbc.queryForList("""
                SELECT site, actor_name, action, entity, entity_id, summary
                FROM studio.audit_event
                WHERE site = ? AND action = ? AND entity = ? AND entity_id = ?
                """, site, action, entity, entityId);
        assertThat(rows).hasSize(1);
        Map<String, Object> row = rows.getFirst();
        assertThat(row.get("actor_name")).isEqualTo(actorName);
        assertThat(row.get("summary")).isEqualTo(summary);
    }

    private int auditCount() {
        var count = jdbc.queryForObject("SELECT count(*) FROM studio.audit_event", Integer.class);
        return count == null ? 0 : count;
    }

    private String token() {
        var accountId = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO identity.account (id, name, email, password_hash, enabled, created_at, updated_at)
                VALUES (?, ?, ?, ?, true, ?, ?)
                """, accountId, ACTOR, ACTOR + "@example.test", passwords.encode(PASSWORD), now, now);
        jdbc.update("""
                INSERT INTO identity.account_permission (account_id, permission, created_at, updated_at)
                VALUES (?, 'studio.admin', ?, ?)
                """, accountId, now, now);
        return sessions.create(new SessionCreateRequest(ACTOR, PASSWORD)).token();
    }

    private static MockPart jsonPart(String name, String json) {
        var part = new MockPart(name, json.getBytes(StandardCharsets.UTF_8));
        part.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        return part;
    }

    private static byte[] jpeg() throws IOException {
        var image = new BufferedImage(32, 24, BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        try {
            graphics.setColor(Color.RED);
            graphics.fillRect(0, 0, 32, 24);
        } finally {
            graphics.dispose();
        }
        var output = new ByteArrayOutputStream();
        if (!ImageIO.write(image, "jpg", output)) {
            throw new IllegalStateException("JPEG writer unavailable");
        }
        return output.toByteArray();
    }

    private static Path createStorage() {
        try {
            return Files.createTempDirectory("platform-audit-wire-test-");
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
