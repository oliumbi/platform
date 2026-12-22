package ch.oliumbi.platform.unclet.api;

import ch.oliumbi.platform.identity.api.SessionCreateRequest;
import ch.oliumbi.platform.identity.api.SessionService;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.time.OffsetDateTime;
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
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class UncletAdminIntegrationTest {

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
        jdbc.update("DELETE FROM unclet.showcase_image");
        jdbc.update("DELETE FROM unclet.showcase");
        jdbc.update("DELETE FROM unclet.review");
        jdbc.update("DELETE FROM unclet.inquiry");
        jdbc.update("DELETE FROM jublawoma.donation_commitment");
        jdbc.update("DELETE FROM jublawoma.donation_item");
        jdbc.update("DELETE FROM jublawoma.donation");
        jdbc.update("DELETE FROM jublawoma.story_image");
        jdbc.update("DELETE FROM jublawoma.story");
        jdbc.update("DELETE FROM jublawoma.promotion");
        jdbc.update("DELETE FROM jublawoma.event");
        jdbc.update("DELETE FROM jublawoma.member");
        jdbc.update("DELETE FROM zelglihof.product_reservation");
        jdbc.update("DELETE FROM zelglihof.product_variant");
        jdbc.update("DELETE FROM zelglihof.product");
        jdbc.update("DELETE FROM zelglihof.article_image");
        jdbc.update("DELETE FROM zelglihof.article");
        jdbc.update("DELETE FROM zelglihof.promotion");
        jdbc.update("DELETE FROM assets.image_variant");
        jdbc.update("DELETE FROM assets.image");
    }

    @Test
    void adminEndpointsRequireSessionAndSitePermission() throws Exception {
        mvc.perform(get("/api/v1/admin/unclet/showcases"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));
        mvc.perform(get("/api/v1/admin/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer wrong-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));

        var jublawomaToken = token("jublawoma-manager", "jublawoma.manage");
        mvc.perform(get("/api/v1/admin/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jublawomaToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));

        var siteToken = token("unclet-manager", "unclet.manage");
        mvc.perform(get("/api/v1/admin/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + siteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());

        var adminToken = token("admin", "studio.admin");
        mvc.perform(get("/api/v1/admin/unclet/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void showcaseCrudPublicationConflictAndGalleryCrud() throws Exception {
        var token = token("manager", "unclet.manage");
        var coverId = insertImage("unclet", true, "Cover alt");
        var galleryId = insertImage("unclet", true, "Gallery alt");
        var today = LocalDate.now().toString();

        var created = mvc.perform(post("/api/v1/admin/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseBody("my-showcase", "My Showcase", "Zurich", 12, coverId, true, today, "Body")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("my-showcase"))
                .andExpect(jsonPath("$.guestCount").value(12))
                .andReturn();
        var showcaseId = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.id"));
        var updatedAt = (String) JsonPath.read(created.getResponse().getContentAsString(), "$.updatedAt");

        mvc.perform(get("/api/v1/public/unclet/showcases"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].slug").value("my-showcase"));
        mvc.perform(get("/api/v1/public/unclet/showcases/my-showcase"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("My Showcase"));

        mvc.perform(post("/api/v1/admin/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseBody("my-showcase", "Duplicate", "Zurich", 12, null, false, null, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        mvc.perform(post("/api/v1/admin/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseBody("missing-date", "Title", "Zurich", 12, null, true, null, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/admin/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseBody("Bad Slug", "Title", "Zurich", -1, null, false, null, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/admin/unclet/showcases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseBody("wrong-image", "Title", "Zurich", 12,
                                insertImage("jublawoma", true, "Wrong site"), false, null, null)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));

        var imageCreated = mvc.perform(post("/api/v1/admin/unclet/showcase-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseImageBody(showcaseId, galleryId, "Gallery description")))
                .andExpect(status().isCreated())
                .andReturn();
        var imageUpdatedAt = (String) JsonPath.read(imageCreated.getResponse().getContentAsString(), "$.updatedAt");
        mvc.perform(post("/api/v1/admin/unclet/showcase-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseImageBody(showcaseId, galleryId, "Duplicate")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        mvc.perform(get("/api/v1/admin/unclet/showcase-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("showcaseId", showcaseId.toString())
                        .param("search", "gallery"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));
        mvc.perform(put("/api/v1/admin/unclet/showcase-images/" + showcaseId + "/" + galleryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseImageUpdateBody(showcaseId, coverId, "Wrong key", imageUpdatedAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(put("/api/v1/admin/unclet/showcase-images/" + showcaseId + "/" + galleryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseImageUpdateBody(showcaseId, galleryId, "Updated gallery", imageUpdatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Updated gallery"));
        mvc.perform(get("/api/v1/public/unclet/showcases/my-showcase"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gallery.length()").value(1))
                .andExpect(jsonPath("$.gallery[0].alt").value("Updated gallery"));

        mvc.perform(put("/api/v1/admin/unclet/showcases/" + showcaseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseUpdateBody("my-showcase", "Unpublished", "Zurich", 12, coverId,
                                false, today, "Body", updatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.published").value(false));
        mvc.perform(get("/api/v1/public/unclet/showcases/my-showcase"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/public/unclet/showcases"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty());
        mvc.perform(put("/api/v1/admin/unclet/showcases/" + showcaseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(showcaseUpdateBody("my-showcase", "Stale", "Zurich", 12, coverId,
                                false, today, "Body", updatedAt)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));

        mvc.perform(delete("/api/v1/admin/unclet/showcase-images/" + showcaseId + "/" + galleryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/admin/unclet/showcase-images/" + showcaseId + "/" + galleryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/admin/unclet/showcases/" + showcaseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM unclet.showcase_image", Integer.class)).isZero();
        mvc.perform(get("/api/v1/admin/unclet/showcases/" + showcaseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
    }

    @Test
    void reviewModerationCrudSearchSortAndPublicVisibility() throws Exception {
        var token = token("manager", "unclet.manage");

        var created = mvc.perform(post("/api/v1/admin/unclet/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewBody(5, "  Guest One  ", "Great catering", false)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Guest One"))
                .andExpect(jsonPath("$.visible").value(false))
                .andExpect(jsonPath("$.submissionId").doesNotExist())
                .andReturn();
        var reviewId = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.id"));
        var updatedAt = (String) JsonPath.read(created.getResponse().getContentAsString(), "$.updatedAt");

        mvc.perform(get("/api/v1/public/unclet/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty());

        mvc.perform(post("/api/v1/admin/unclet/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewBody(6, "Bad", "Invalid stars", true)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        mvc.perform(put("/api/v1/admin/unclet/reviews/" + reviewId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewUpdateBody(5, "Guest One", "Great catering", true, updatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visible").value(true));
        mvc.perform(get("/api/v1/public/unclet/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].name").value("Guest One"));

        mvc.perform(put("/api/v1/admin/unclet/reviews/" + reviewId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewUpdateBody(5, "Stale", "Great catering", true, updatedAt)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));

        // Public submissions arrive hidden and are visible to moderation.
        var submissionId = UUID.randomUUID();
        mvc.perform(post("/api/v1/public/unclet/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"submissionId":"%s","stars":4,"name":"Public Guest","description":"Submitted review","website":""}
                                """.formatted(submissionId)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/admin/unclet/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("search", "public"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].visible").value(false))
                .andExpect(jsonPath("$.content[0].submissionId").doesNotExist());
        mvc.perform(get("/api/v1/admin/unclet/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Guest One"))
                .andExpect(jsonPath("$.content[1].name").value("Public Guest"));
        mvc.perform(get("/api/v1/admin/unclet/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("page", "0")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(2));
        mvc.perform(get("/api/v1/admin/unclet/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "bad,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        mvc.perform(delete("/api/v1/admin/unclet/reviews/" + reviewId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/admin/unclet/reviews/" + reviewId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(delete("/api/v1/admin/unclet/reviews/" + reviewId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void inquiryListGetStatusUpdateValidationConflictAndDelete() throws Exception {
        var token = token("manager", "unclet.manage");
        var submissionId = UUID.randomUUID();
        var futureDate = LocalDate.now().plusDays(10).toString();
        mvc.perform(post("/api/v1/public/unclet/inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "submissionId": "%s",
                                  "name": "Event Person",
                                  "email": "person@example.test",
                                  "phone": "+41 79 000 00 00",
                                  "date": "%s",
                                  "location": "Hall",
                                  "guests": 25,
                                  "note": "Please call",
                                  "website": ""
                                }
                                """.formatted(submissionId, futureDate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("accepted"));

        var inquiryId = UUID.fromString((String) jdbc.queryForObject(
                "SELECT id::text FROM unclet.inquiry WHERE submission_id = ?", String.class, submissionId));
        var created = mvc.perform(get("/api/v1/admin/unclet/inquiries/" + inquiryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("new"))
                .andExpect(jsonPath("$.name").value("Event Person"))
                .andExpect(jsonPath("$.eventOn").value(futureDate))
                .andExpect(jsonPath("$.guestCount").value(25))
                .andExpect(jsonPath("$.submissionId").value(submissionId.toString()))
                .andReturn();
        var updatedAt = (String) JsonPath.read(created.getResponse().getContentAsString(), "$.updatedAt");

        mvc.perform(get("/api/v1/admin/unclet/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("search", "event"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(inquiryId.toString()));

        mvc.perform(put("/api/v1/admin/unclet/inquiries/" + inquiryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inquiryUpdateBody("in-progress", updatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("in-progress"));
        mvc.perform(put("/api/v1/admin/unclet/inquiries/" + inquiryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inquiryUpdateBody("completed", updatedAt)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        mvc.perform(put("/api/v1/admin/unclet/inquiries/" + inquiryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inquiryUpdateBody("bogus", updatedAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        mvc.perform(delete("/api/v1/admin/unclet/inquiries/" + inquiryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/admin/unclet/inquiries/" + inquiryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(delete("/api/v1/admin/unclet/inquiries/" + inquiryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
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

    private static String showcaseBody(String slug,
                                       String title,
                                       String location,
                                       int guestCount,
                                       UUID imageId,
                                       boolean published,
                                       String publishedOn,
                                       String body) {
        return """
                {
                  "slug": "%s",
                  "title": "%s",
                  "location": "%s",
                  "guestCount": %s,
                  "imageId": %s,
                  "published": %s,
                  "publishedOn": %s,
                  "body": %s
                }
                """.formatted(slug, title, location, guestCount, jsonString(imageId), published,
                jsonString(publishedOn), jsonString(body));
    }

    private static String showcaseUpdateBody(String slug,
                                             String title,
                                             String location,
                                             int guestCount,
                                             UUID imageId,
                                             boolean published,
                                             String publishedOn,
                                             String body,
                                             String updatedAt) {
        return "{\"values\":"
                + showcaseBody(slug, title, location, guestCount, imageId, published, publishedOn, body)
                + ",\"updatedAt\":\"" + updatedAt + "\"}";
    }

    private static String showcaseImageBody(UUID showcaseId, UUID imageId, String description) {
        return """
                {"showcaseId":"%s","imageId":"%s","description":"%s"}
                """.formatted(showcaseId, imageId, description);
    }

    private static String showcaseImageUpdateBody(UUID showcaseId,
                                                  UUID imageId,
                                                  String description,
                                                  String updatedAt) {
        return "{\"values\":" + showcaseImageBody(showcaseId, imageId, description)
                + ",\"updatedAt\":\"" + updatedAt + "\"}";
    }

    private static String reviewBody(int stars, String name, String description, boolean visible) {
        return """
                {"stars":%s,"name":"%s","description":"%s","visible":%s}
                """.formatted(stars, name, description, visible);
    }

    private static String reviewUpdateBody(int stars,
                                           String name,
                                           String description,
                                           boolean visible,
                                           String updatedAt) {
        return "{\"values\":" + reviewBody(stars, name, description, visible)
                + ",\"updatedAt\":\"" + updatedAt + "\"}";
    }

    private static String inquiryUpdateBody(String status, String updatedAt) {
        return "{\"values\":{\"status\":\"" + status + "\"},\"updatedAt\":\"" + updatedAt + "\"}";
    }

    private static String jsonString(Object value) {
        if (value == null) {
            return "null";
        }
        return "\"" + value.toString().replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
