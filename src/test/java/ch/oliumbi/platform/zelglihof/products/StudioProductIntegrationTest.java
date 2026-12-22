package ch.oliumbi.platform.zelglihof.products;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.oliumbi.platform.identity.api.SessionCreateRequest;
import ch.oliumbi.platform.identity.api.SessionService;
import com.jayway.jsonpath.JsonPath;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(
        properties = {
            "ZELGLIHOF_REQUESTS_EMAIL=inbox@zelglihof.test",
            "ZELGLIHOF_NEWSLETTER_EMAIL=newsletter@zelglihof.test",
            "MESSAGING_SENDER_EMAIL=sender@zelglihof.test",
            "ZELGLIHOF_PUBLIC_URL=https://zelglihof.test",
            "messaging.worker.initial-delay-ms=3600000"
        })
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class StudioProductIntegrationTest {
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
    private SessionService sessions;

    private MockMvc mvc;

    @BeforeEach
    void clean() {
        cleanTables();
    }

    @AfterEach
    void cleanAfter() {
        cleanTables();
    }

    private void cleanTables() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        jdbc.update("DELETE FROM studio.notification");
        jdbc.update("DELETE FROM queue.message");
        jdbc.update("DELETE FROM studio.account_notification");
        jdbc.update("DELETE FROM identity.account");
        jdbc.update("DELETE FROM zelglihof.product_reservation");
        jdbc.update("DELETE FROM zelglihof.product_variant");
        jdbc.update("DELETE FROM zelglihof.product");
        jdbc.update("DELETE FROM zelglihof.article_image");
        jdbc.update("DELETE FROM zelglihof.article");
        jdbc.update("DELETE FROM zelglihof.promotion");
        jdbc.update("DELETE FROM zelglihof.inquiry");
        jdbc.update("DELETE FROM zelglihof.subscriber");
        jdbc.update("DELETE FROM zelglihof.campaign");
        jdbc.update("DELETE FROM assets.image_variant");
        jdbc.update("DELETE FROM assets.image");
    }

    @Test
    void productAndVariantCrudArchiveDeleteRulesImagesAndPublicVisibility() throws Exception {
        var token = token("manager", "zelglihof.manage");
        var imageId = insertImage("zelglihof", true, "Hofkiste alt");
        var wrongSiteImageId = insertImage("unclet", true, "Wrong site");
        var now = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);

        mvc.perform(post("/api/v1/studio/zelglihof/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody(
                                "Bad window",
                                "Description",
                                "Body",
                                null,
                                true,
                                true,
                                now.plusDays(2).toString(),
                                now.plusDays(1).toString())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/studio/zelglihof/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody(
                                "Equal window",
                                "Description",
                                "Body",
                                null,
                                true,
                                true,
                                now.toString(),
                                now.toString())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/studio/zelglihof/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody(
                                "Wrong image", "Description", "Body", wrongSiteImageId, true, true, null, null)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));

        var created = mvc.perform(post("/api/v1/studio/zelglihof/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody("  Hofkiste  ", "Description", "Body", imageId, true, true, null, null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Hofkiste"))
                .andExpect(jsonPath("$.imageId").value(imageId.toString()))
                .andExpect(jsonPath("$.archivedAt").doesNotExist())
                .andExpect(jsonPath("$.archivedBy").doesNotExist())
                .andReturn();
        var productId = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.id"));
        var productUpdatedAt = (String) JsonPath.read(created.getResponse().getContentAsString(), "$.updatedAt");

        var offSeasonCreated = mvc.perform(post("/api/v1/studio/zelglihof/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody(
                                "Saisonkiste",
                                "Description",
                                "Body",
                                null,
                                true,
                                true,
                                now.plusDays(1).toString(),
                                now.plusDays(3).toString())))
                .andExpect(status().isCreated())
                .andReturn();
        var offSeasonId =
                UUID.fromString(JsonPath.read(offSeasonCreated.getResponse().getContentAsString(), "$.id"));
        mvc.perform(post("/api/v1/studio/zelglihof/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody("Versteckt", "Description", "Body", null, false, false, null, null)))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/v1/public/zelglihof/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2));

        mvc.perform(put("/api/v1/studio/zelglihof/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productUpdateBody(
                                "Stale",
                                "Description",
                                "Body",
                                null,
                                true,
                                true,
                                null,
                                null,
                                now.minusDays(1).toString())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        mvc.perform(put("/api/v1/studio/zelglihof/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productUpdateBody(
                                "", "Description", "Body", null, true, true, null, null, productUpdatedAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        var updatedProduct = mvc.perform(put("/api/v1/studio/zelglihof/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productUpdateBody(
                                "Hofkiste Neu", "Description", "Body", null, true, true, null, null, productUpdatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Hofkiste Neu"))
                .andReturn();
        var productUpdatedAt2 =
                (String) JsonPath.read(updatedProduct.getResponse().getContentAsString(), "$.updatedAt");
        assertThat(productUpdatedAt2).isNotEqualTo(productUpdatedAt);
        mvc.perform(get("/api/v1/public/zelglihof/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.name == 'Hofkiste Neu')]").isNotEmpty());

        mvc.perform(get("/api/v1/studio/zelglihof/product-variants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/studio/zelglihof/product-variants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(variantBody(productId, "Wrong image", null, wrongSiteImageId, "CHF 1.00", 1)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(post("/api/v1/studio/zelglihof/product-variants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(variantBody(productId, "Negative", null, null, "CHF 1.00", -1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/studio/zelglihof/product-variants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(variantBody(UUID.randomUUID(), "Missing product", null, null, "CHF 1.00", 1)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));

        var variantCreated = mvc.perform(post("/api/v1/studio/zelglihof/product-variants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(variantBody(productId, "Klein", "Kleine Kiste", imageId, "CHF 20.00", 5)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Klein"))
                .andExpect(jsonPath("$.quantity").value(5))
                .andExpect(jsonPath("$.description").value("Kleine Kiste"))
                .andReturn();
        var variantId =
                UUID.fromString(JsonPath.read(variantCreated.getResponse().getContentAsString(), "$.id"));
        var variantUpdatedAt =
                (String) JsonPath.read(variantCreated.getResponse().getContentAsString(), "$.updatedAt");
        mvc.perform(post("/api/v1/studio/zelglihof/product-variants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(variantBody(productId, "Gross", null, null, "CHF 40.00", null)))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/v1/studio/zelglihof/product-variants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("productId", productId.toString())
                        .param("search", "klein"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(variantId.toString()));
        mvc.perform(get("/api/v1/studio/zelglihof/product-variants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("productId", productId.toString())
                        .param("sort", "name,asc")
                        .param("size", "1")
                        .param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Klein"))
                .andExpect(jsonPath("$.page.totalElements").value(2));
        mvc.perform(get("/api/v1/studio/zelglihof/product-variants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("productId", productId.toString())
                        .param("sort", "unknown,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        mvc.perform(get("/api/v1/public/zelglihof/products/" + productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.variants.length()").value(2));

        mvc.perform(put("/api/v1/studio/zelglihof/product-variants/" + variantId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(variantUpdateBody(
                                offSeasonId, "Klein", "Kleine Kiste", imageId, "CHF 20.00", 5, variantUpdatedAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        var updatedVariant = mvc.perform(put("/api/v1/studio/zelglihof/product-variants/" + variantId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(variantUpdateBody(
                                productId, "Klein Plus", "Kleine Kiste", imageId, "CHF 22.00", 4, variantUpdatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Klein Plus"))
                .andExpect(jsonPath("$.quantity").value(4))
                .andReturn();
        var variantUpdatedAt2 =
                (String) JsonPath.read(updatedVariant.getResponse().getContentAsString(), "$.updatedAt");
        assertThat(variantUpdatedAt2).isNotEqualTo(variantUpdatedAt);
        mvc.perform(put("/api/v1/studio/zelglihof/product-variants/" + variantId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(variantUpdateBody(productId, "Stale", null, null, "CHF 1.00", 1, variantUpdatedAt)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));

        mvc.perform(post("/api/v1/studio/zelglihof/product-variants/" + variantId + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(archiveBody(now.minusDays(1).toString())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        var archivedVariant = mvc.perform(post("/api/v1/studio/zelglihof/product-variants/" + variantId + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(archiveBody(variantUpdatedAt2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.archivedAt").isNotEmpty())
                .andExpect(jsonPath("$.archivedBy").value("manager"))
                .andReturn();
        var archivedVariantUpdatedAt =
                (String) JsonPath.read(archivedVariant.getResponse().getContentAsString(), "$.updatedAt");
        mvc.perform(post("/api/v1/studio/zelglihof/product-variants/" + variantId + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(archiveBody(archivedVariantUpdatedAt)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        mvc.perform(get("/api/v1/public/zelglihof/products/" + productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.variants.length()").value(1))
                .andExpect(jsonPath("$.variants[0].name").value("Gross"));

        mvc.perform(delete("/api/v1/studio/zelglihof/product-variants/" + variantId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM zelglihof.product_variant", Integer.class))
                .isEqualTo(2);

        mvc.perform(post("/api/v1/studio/zelglihof/products/" + productId + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(archiveBody(now.minusDays(1).toString())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        var archivedProduct = mvc.perform(post("/api/v1/studio/zelglihof/products/" + productId + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(archiveBody(productUpdatedAt2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.archivedAt").isNotEmpty())
                .andExpect(jsonPath("$.archivedBy").value("manager"))
                .andReturn();
        var archivedProductUpdatedAt =
                (String) JsonPath.read(archivedProduct.getResponse().getContentAsString(), "$.updatedAt");
        mvc.perform(post("/api/v1/studio/zelglihof/products/" + productId + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(archiveBody(archivedProductUpdatedAt)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        mvc.perform(get("/api/v1/public/zelglihof/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1));
        mvc.perform(get("/api/v1/public/zelglihof/products/" + productId)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/studio/zelglihof/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM zelglihof.product WHERE id = ?", Integer.class, productId))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM zelglihof.product_variant", Integer.class))
                .isEqualTo(2);

        mvc.perform(get("/api/v1/studio/zelglihof/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("search", "hofkiste"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].archivedBy").value("manager"));
        mvc.perform(get("/api/v1/studio/zelglihof/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "name,asc")
                        .param("size", "2")
                        .param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.page.totalElements").value(3));
        mvc.perform(get("/api/v1/studio/zelglihof/products/" + UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(get("/api/v1/studio/zelglihof/product-variants/" + UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
    }

    @Test
    void requiresSessionAndZelglihofPermission() throws Exception {
        var outsider = token("outsider", "jublawoma.manage");
        var manager = token("manager", "zelglihof.manage");
        var endpoints = new String[] {"/api/v1/studio/zelglihof/products", "/api/v1/studio/zelglihof/product-variants"};
        for (var endpoint : endpoints) {
            mvc.perform(get(endpoint))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));
            mvc.perform(get(endpoint).header(HttpHeaders.AUTHORIZATION, "Bearer wrong-token"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));
            mvc.perform(get(endpoint).header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        }
        mvc.perform(get("/api/v1/studio/zelglihof/products").header(HttpHeaders.AUTHORIZATION, "Bearer " + manager))
                .andExpect(status().isOk());
    }

    private String token(String name, String... permissions) {
        var accountId = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO identity.account (id, name, email, password_hash, enabled, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, accountId, name, name + "@example.test", passwords.encode(PASSWORD), true, now, now);
        for (var permission : permissions) {
            jdbc.update("""
                    INSERT INTO identity.account_permission (account_id, permission, created_at, updated_at)
                    VALUES (?, ?, ?, ?)
                    """, accountId, permission, now, now);
        }
        return sessions.create(new SessionCreateRequest(name, PASSWORD)).token();
    }

    private UUID insertImage(String site, boolean visible, String alt) {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO assets.image (id, site, "public", alt, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, id, site, visible, alt, now, now);
        return id;
    }

    private static String productBody(
            String name,
            String description,
            String body,
            UUID imageId,
            boolean visible,
            boolean reservable,
            String startsAt,
            String endsAt) {
        return """
                {
                  "name": %s,
                  "description": "%s",
                  "body": "%s",
                  "imageId": %s,
                  "visible": %s,
                  "reservable": %s,
                  "startsAt": %s,
                  "endsAt": %s
                }
                """.formatted(
                        jsonString(name),
                        description,
                        body,
                        jsonString(imageId),
                        visible,
                        reservable,
                        jsonString(startsAt),
                        jsonString(endsAt));
    }

    private static String productUpdateBody(
            String name,
            String description,
            String body,
            UUID imageId,
            boolean visible,
            boolean reservable,
            String startsAt,
            String endsAt,
            String updatedAt) {
        return "{\"values\":" + productBody(name, description, body, imageId, visible, reservable, startsAt, endsAt)
                + ",\"updatedAt\":" + jsonString(updatedAt) + "}";
    }

    private static String variantBody(
            UUID productId, String name, String description, UUID imageId, String price, Integer quantity) {
        return """
                {
                  "productId": "%s",
                  "name": "%s",
                  "description": %s,
                  "imageId": %s,
                  "price": "%s",
                  "quantity": %s
                }
                """.formatted(
                        productId,
                        name,
                        jsonString(description),
                        jsonString(imageId),
                        price,
                        quantity == null ? "null" : quantity.toString());
    }

    private static String variantUpdateBody(
            UUID productId,
            String name,
            String description,
            UUID imageId,
            String price,
            Integer quantity,
            String updatedAt) {
        return "{\"values\":" + variantBody(productId, name, description, imageId, price, quantity) + ",\"updatedAt\":"
                + jsonString(updatedAt) + "}";
    }

    private static String archiveBody(String updatedAt) {
        return "{\"updatedAt\":" + jsonString(updatedAt) + "}";
    }

    private static String jsonString(Object value) {
        if (value == null) {
            return "null";
        }
        return "\"" + value.toString().replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
