package ch.oliumbi.platform.zelglihof.reservations;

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
class StudioReservationIntegrationTest {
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
    void productReservationStatusCancelRestoresStockOnceAndListFilters() throws Exception {
        var token = token("manager", "zelglihof.manage");
        var now = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
        var product1 = insertProduct("Hofkiste", true, true);
        var product2 = insertProduct("Saisonkiste", true, true);
        var variant1 = insertVariant(product1, "Klein", 5);
        var variant2 = insertVariant(product2, "Unbegrenzt", null);
        var reservation1 = insertReservation(
                product1,
                variant1,
                "Hofkiste",
                "Klein",
                5,
                "Anna Muster",
                "new",
                2,
                now.minusMinutes(3),
                now.minusMinutes(3));
        var reservation2 = insertReservation(
                product2,
                variant2,
                "Saisonkiste",
                "Unbegrenzt",
                null,
                "Beat Beispiel",
                "in-progress",
                1,
                now.minusMinutes(2),
                now.minusMinutes(2));
        var reservation3 = insertReservation(
                product1,
                variant1,
                "Hofkiste",
                "Klein",
                5,
                "Clara Beispiel",
                "new",
                1,
                now.minusMinutes(1),
                now.minusMinutes(1));

        mvc.perform(get("/api/v1/studio/zelglihof/product-reservations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(3));
        mvc.perform(get("/api/v1/studio/zelglihof/product-reservations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("search", "anna"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(reservation1.toString()));
        mvc.perform(get("/api/v1/studio/zelglihof/product-reservations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("productId", product1.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2));
        mvc.perform(get("/api/v1/studio/zelglihof/product-reservations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "name,asc")
                        .param("size", "2")
                        .param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Clara Beispiel"))
                .andExpect(jsonPath("$.page.totalElements").value(3));
        mvc.perform(get("/api/v1/studio/zelglihof/product-reservations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("productId", "bad"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(get("/api/v1/studio/zelglihof/product-reservations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "unknown,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(get("/api/v1/studio/zelglihof/product-reservations/" + reservation1)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productName").value("Hofkiste"))
                .andExpect(jsonPath("$.status").value("new"))
                .andExpect(jsonPath("$.stockRestored").value(false))
                .andExpect(jsonPath("$.cancelledAt").doesNotExist());
        mvc.perform(get("/api/v1/studio/zelglihof/product-reservations/" + UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));

        var reservation1Token = reservationUpdatedAt(reservation1);
        var reservation3Token = reservationUpdatedAt(reservation3);

        mvc.perform(put("/api/v1/studio/zelglihof/product-reservations/" + reservation3)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reservationUpdateBody("cancelled", reservation3Token)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        mvc.perform(put("/api/v1/studio/zelglihof/product-reservations/" + reservation3)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reservationUpdateBody("bogus", reservation3Token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        var statusUpdated = mvc.perform(put("/api/v1/studio/zelglihof/product-reservations/" + reservation3)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reservationUpdateBody("in-progress", reservation3Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("in-progress"))
                .andReturn();
        var reservation3Token2 =
                (String) JsonPath.read(statusUpdated.getResponse().getContentAsString(), "$.updatedAt");
        mvc.perform(put("/api/v1/studio/zelglihof/product-reservations/" + reservation3)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reservationUpdateBody("completed", reservation3Token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        var statusCompleted = mvc.perform(put("/api/v1/studio/zelglihof/product-reservations/" + reservation3)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reservationUpdateBody("completed", reservation3Token2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("completed"))
                .andReturn();
        var reservation3Token3 =
                (String) JsonPath.read(statusCompleted.getResponse().getContentAsString(), "$.updatedAt");
        mvc.perform(post("/api/v1/studio/zelglihof/product-reservations/" + reservation3 + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cancelBody(reservation3Token3, "Too late")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        assertThat(jdbc.queryForObject(
                        "SELECT quantity FROM zelglihof.product_variant WHERE id = ?", Integer.class, variant1))
                .isEqualTo(5);
        mvc.perform(put("/api/v1/studio/zelglihof/product-reservations/" + UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reservationUpdateBody("completed", reservation3Token3)))
                .andExpect(status().isNotFound());

        mvc.perform(post("/api/v1/studio/zelglihof/product-reservations/" + reservation1 + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cancelBody(now.minusDays(1).toString(), "Stale")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        mvc.perform(post("/api/v1/studio/zelglihof/product-reservations/" + reservation1 + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cancelBody(reservation1Token, "x".repeat(501))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        var cancelled = mvc.perform(post("/api/v1/studio/zelglihof/product-reservations/" + reservation1 + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cancelBody(reservation1Token, "Nicht abgeholt")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("cancelled"))
                .andExpect(jsonPath("$.cancelledBy").value("manager"))
                .andExpect(jsonPath("$.cancellationReason").value("Nicht abgeholt"))
                .andExpect(jsonPath("$.stockRestored").value(true))
                .andExpect(jsonPath("$.cancelledAt").isNotEmpty())
                .andReturn();
        var reservation1CancelToken =
                (String) JsonPath.read(cancelled.getResponse().getContentAsString(), "$.updatedAt");
        assertThat(reservation1CancelToken).isNotEqualTo(reservation1Token);
        assertThat(jdbc.queryForObject(
                        "SELECT quantity FROM zelglihof.product_variant WHERE id = ?", Integer.class, variant1))
                .isEqualTo(7);
        var cancelledRow = jdbc.queryForMap("""
                SELECT status, cancelled_at, cancelled_by, cancellation_reason, stock_restored
                FROM zelglihof.product_reservation WHERE id = ?
                """, reservation1);
        assertThat(cancelledRow.get("status")).isEqualTo("cancelled");
        assertThat(cancelledRow.get("cancelled_at")).isNotNull();
        assertThat(cancelledRow.get("cancelled_by")).isEqualTo("manager");
        assertThat(cancelledRow.get("cancellation_reason")).isEqualTo("Nicht abgeholt");
        assertThat(cancelledRow.get("stock_restored")).isEqualTo(true);
        mvc.perform(get("/api/v1/public/zelglihof/products/" + product1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.variants[0].quantity").value(7))
                .andExpect(jsonPath("$.variants[0].stock.remaining").value(7));

        mvc.perform(post("/api/v1/studio/zelglihof/product-reservations/" + reservation1 + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cancelBody(reservation1CancelToken, "Again")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        mvc.perform(post("/api/v1/studio/zelglihof/product-reservations/" + reservation1 + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cancelBody(reservation1Token, "Stale again")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        assertThat(jdbc.queryForObject(
                        "SELECT quantity FROM zelglihof.product_variant WHERE id = ?", Integer.class, variant1))
                .isEqualTo(7);
        mvc.perform(put("/api/v1/studio/zelglihof/product-reservations/" + reservation1)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reservationUpdateBody("completed", reservation1CancelToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));

        var reservation2Token = reservationUpdatedAt(reservation2);
        mvc.perform(post("/api/v1/studio/zelglihof/product-reservations/" + reservation2 + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cancelBody(reservation2Token, null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("cancelled"))
                .andExpect(jsonPath("$.stockRestored").value(false))
                .andExpect(jsonPath("$.cancellationReason").doesNotExist());
        assertThat(jdbc.queryForObject(
                        "SELECT quantity FROM zelglihof.product_variant WHERE id = ?", Integer.class, variant2))
                .isNull();

        mvc.perform(post("/api/v1/studio/zelglihof/product-reservations/" + UUID.randomUUID() + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cancelBody(reservation1CancelToken, null)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(delete("/api/v1/studio/zelglihof/product-reservations/" + reservation1)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM zelglihof.product_reservation", Integer.class))
                .isEqualTo(3);
    }

    @Test
    void requiresSessionAndZelglihofPermission() throws Exception {
        var outsider = token("outsider", "jublawoma.manage");
        var manager = token("manager", "zelglihof.manage");
        var endpoints = new String[] {"/api/v1/studio/zelglihof/product-reservations"};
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
            mvc.perform(get(endpoint).header(HttpHeaders.AUTHORIZATION, "Bearer " + manager))
                    .andExpect(status().isOk());
        }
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

    private UUID insertProduct(String name, boolean visible, boolean reservable) {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
        jdbc.update("""
                INSERT INTO zelglihof.product (
                    id, name, description, body, visible, reservable, created_at, updated_at
                )
                VALUES (?, ?, 'Beschreibung', 'Inhalt', ?, ?, ?, ?)
                """, id, name, visible, reservable, now, now);
        return id;
    }

    private UUID insertVariant(UUID productId, String name, Integer quantity) {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
        jdbc.update("""
                INSERT INTO zelglihof.product_variant (
                    id, product_id, name, description, price, quantity, created_at, updated_at
                )
                VALUES (?, ?, ?, 'Variante', 'CHF 20.00', ?, ?, ?)
                """, id, productId, name, quantity, now, now);
        return id;
    }

    private UUID insertReservation(
            UUID productId,
            UUID variantId,
            String productName,
            String variantName,
            Integer variantQuantity,
            String name,
            String status,
            int quantity,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {
        var id = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO zelglihof.product_reservation (
                    id, product_id, product_variant_id, product_name, variant_name, variant_description,
                    variant_quantity, variant_price, name, phone, email, quantity, note, status,
                    submission_id, created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, 'Variante', ?, 'CHF 20.00', ?, '+41 79 123 45 67', ?, ?, 'Ablage', ?, ?, ?, ?)
                """,
                id,
                productId,
                variantId,
                productName,
                variantName,
                variantQuantity,
                name,
                name.toLowerCase().replace(" ", ".") + "@example.test",
                quantity,
                status,
                UUID.randomUUID(),
                createdAt,
                updatedAt);
        return id;
    }

    private String reservationUpdatedAt(UUID id) {
        var value = jdbc.queryForObject(
                "SELECT updated_at FROM zelglihof.product_reservation WHERE id = ?", OffsetDateTime.class, id);
        return value == null ? null : value.toString();
    }

    private static String reservationUpdateBody(String status, String updatedAt) {
        return "{\"values\":{\"status\":\"" + status + "\"},\"updatedAt\":" + jsonString(updatedAt) + "}";
    }

    private static String cancelBody(String updatedAt, String reason) {
        return "{\"updatedAt\":" + jsonString(updatedAt) + ",\"reason\":" + jsonString(reason) + "}";
    }

    private static String jsonString(Object value) {
        if (value == null) {
            return "null";
        }
        return "\"" + value.toString().replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
