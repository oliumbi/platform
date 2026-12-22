package ch.oliumbi.platform.jublawoma.api;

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
class JublawomaAdminIntegrationTest {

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
        jdbc.update("DELETE FROM jublawoma.donation_commitment");
        jdbc.update("DELETE FROM jublawoma.donation_item");
        jdbc.update("DELETE FROM jublawoma.donation");
        jdbc.update("DELETE FROM jublawoma.story_image");
        jdbc.update("DELETE FROM jublawoma.story");
        jdbc.update("DELETE FROM jublawoma.promotion");
        jdbc.update("DELETE FROM jublawoma.event");
        jdbc.update("DELETE FROM jublawoma.member");
        jdbc.update("DELETE FROM unclet.showcase_image");
        jdbc.update("DELETE FROM unclet.showcase");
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
        mvc.perform(get("/api/v1/admin/jublawoma/promotions"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));
        mvc.perform(get("/api/v1/admin/jublawoma/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer wrong-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));

        var uncletToken = token("unclet-manager", "unclet.manage");
        mvc.perform(get("/api/v1/admin/jublawoma/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + uncletToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));

        var siteToken = token("jublawoma-manager", "jublawoma.manage");
        mvc.perform(get("/api/v1/admin/jublawoma/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + siteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());

        var adminToken = token("admin", "studio.admin");
        mvc.perform(get("/api/v1/admin/jublawoma/events")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void promotionCrudSearchSortPaginationConflictAndPublicVisibility() throws Exception {
        var token = token("manager", "jublawoma.manage");
        var imageId = insertImage("jublawoma", true, "Promotion alt");
        var wrongSiteImageId = insertImage("unclet", true, "Wrong site");
        var now = OffsetDateTime.now();
        var startsAt = now.minusHours(1).toString();
        var endsAt = now.plusHours(1).toString();

        var created = mvc.perform(post("/api/v1/admin/jublawoma/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promotionBody("  Active promotion  ", "Description", "https://example.test", imageId, startsAt, endsAt)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Active promotion"))
                .andExpect(jsonPath("$.imageId").value(imageId.toString()))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedAt").isNotEmpty())
                .andReturn();
        var id = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.id"));
        var updatedAt = (String) JsonPath.read(created.getResponse().getContentAsString(), "$.updatedAt");

        mvc.perform(get("/api/v1/public/jublawoma/home"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.promotions.length()").value(1))
                .andExpect(jsonPath("$.promotions[0].title").value("Active promotion"));

        mvc.perform(post("/api/v1/admin/jublawoma/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promotionBody("Later promotion", "Description", "/relative", null,
                                now.plusDays(2).toString(), now.plusDays(3).toString())))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/v1/admin/jublawoma/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("search", "active"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(id.toString()));

        mvc.perform(get("/api/v1/admin/jublawoma/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "title,asc")
                        .param("size", "1")
                        .param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Later promotion"))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(2));

        mvc.perform(get("/api/v1/admin/jublawoma/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "title,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Active promotion"))
                .andExpect(jsonPath("$.content[1].title").value("Later promotion"));

        mvc.perform(get("/api/v1/admin/jublawoma/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "unknown,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(get("/api/v1/admin/jublawoma/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("page", "x"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(get("/api/v1/admin/jublawoma/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        mvc.perform(post("/api/v1/admin/jublawoma/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promotionBody("", "Description", "https://example.test", null, startsAt, endsAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"))
                .andExpect(jsonPath("$.error.fields[0].path").value("title"));
        mvc.perform(post("/api/v1/admin/jublawoma/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promotionBody("Bad link", "Description", "javascript:alert(1)", null, startsAt, endsAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/admin/jublawoma/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promotionBody("Bad range", "Description", "/ok", null, endsAt, startsAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/admin/jublawoma/promotions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promotionBody("Wrong image", "Description", "/ok", wrongSiteImageId, startsAt, endsAt)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));

        var invalidUpdate = promotionUpdateBody("", "Description", "/ok", null, startsAt, endsAt, updatedAt);
        mvc.perform(put("/api/v1/admin/jublawoma/promotions/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidUpdate))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"))
                .andExpect(jsonPath("$.error.fields").isArray());

        var staleUpdate = promotionUpdateBody("Stale", "Description", "/ok", null, startsAt, endsAt,
                now.minusDays(1).toString());
        mvc.perform(put("/api/v1/admin/jublawoma/promotions/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(staleUpdate))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));

        var updated = mvc.perform(put("/api/v1/admin/jublawoma/promotions/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promotionUpdateBody("Updated promotion", "Description", "/ok", null, startsAt, endsAt, updatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated promotion"))
                .andReturn();
        assertThat((String) JsonPath.read(updated.getResponse().getContentAsString(), "$.updatedAt"))
                .isNotEqualTo(updatedAt);
        mvc.perform(get("/api/v1/public/jublawoma/home"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.promotions[0].title").value("Updated promotion"));

        mvc.perform(delete("/api/v1/admin/jublawoma/promotions/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/admin/jublawoma/promotions/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(delete("/api/v1/admin/jublawoma/promotions/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
    }

    @Test
    void storyCrudPublicationConflictAndGalleryCrud() throws Exception {
        var token = token("manager", "jublawoma.manage");
        var coverId = insertImage("jublawoma", true, "Cover alt");
        var galleryId = insertImage("jublawoma", true, "Gallery alt");
        var today = LocalDate.now().toString();

        var created = mvc.perform(post("/api/v1/admin/jublawoma/stories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(storyBody("my-story", "My Story", "Description", "Author", coverId, "Body",
                                true, today)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("my-story"))
                .andExpect(jsonPath("$.published").value(true))
                .andReturn();
        var storyId = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.id"));
        var updatedAt = (String) JsonPath.read(created.getResponse().getContentAsString(), "$.updatedAt");

        mvc.perform(get("/api/v1/public/jublawoma/stories/my-story"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("My Story"));

        mvc.perform(post("/api/v1/admin/jublawoma/stories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(storyBody("my-story", "Duplicate", "Description", "Author", null, "Body",
                                false, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        mvc.perform(post("/api/v1/admin/jublawoma/stories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(storyBody("missing-date", "Title", "Description", "Author", null, "Body",
                                true, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/admin/jublawoma/stories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(storyBody("Bad Slug", "Title", "Description", "Author", null, "Body",
                                false, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        var imageCreated = mvc.perform(post("/api/v1/admin/jublawoma/story-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(storyImageBody(storyId, galleryId, "Gallery description")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").value("Gallery description"))
                .andReturn();
        var imageUpdatedAt = (String) JsonPath.read(imageCreated.getResponse().getContentAsString(), "$.updatedAt");

        mvc.perform(post("/api/v1/admin/jublawoma/story-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(storyImageBody(storyId, galleryId, "Duplicate")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        mvc.perform(get("/api/v1/admin/jublawoma/story-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("storyId", storyId.toString())
                        .param("search", "gallery"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].imageId").value(galleryId.toString()));
        mvc.perform(get("/api/v1/admin/jublawoma/story-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        mvc.perform(put("/api/v1/admin/jublawoma/story-images/" + storyId + "/" + galleryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(storyImageUpdateBody(storyId, coverId, "Wrong key", imageUpdatedAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(put("/api/v1/admin/jublawoma/story-images/" + storyId + "/" + galleryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(storyImageUpdateBody(storyId, galleryId, "Updated description", imageUpdatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Updated description"));
        mvc.perform(get("/api/v1/public/jublawoma/stories/my-story"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gallery[0].id").value(galleryId.toString()))
                .andExpect(jsonPath("$.gallery[0].alt").value("Updated description"));

        mvc.perform(put("/api/v1/admin/jublawoma/stories/" + storyId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(storyUpdateBody("my-story", "Unpublished", "Description", "Author", coverId, "Body",
                                false, today, updatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.published").value(false));
        mvc.perform(get("/api/v1/public/jublawoma/stories/my-story"))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/admin/jublawoma/stories/" + storyId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(storyUpdateBody("my-story", "Stale", "Description", "Author", coverId, "Body",
                                false, today, updatedAt)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));

        mvc.perform(delete("/api/v1/admin/jublawoma/story-images/" + storyId + "/" + galleryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/admin/jublawoma/story-images/" + storyId + "/" + galleryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/admin/jublawoma/stories/" + storyId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM jublawoma.story_image", Integer.class)).isZero();
        mvc.perform(get("/api/v1/admin/jublawoma/stories/" + storyId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
    }

    @Test
    void eventAndMemberCrudAffectPublicReads() throws Exception {
        var token = token("manager", "jublawoma.manage");
        var imageId = insertImage("jublawoma", true, "Event alt");

        var eventCreated = mvc.perform(post("/api/v1/admin/jublawoma/events")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventBody("Summer event", "Details", "Club", imageId, LocalDate.now().toString(),
                                LocalDate.now().plusDays(1).toString())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Summer event"))
                .andReturn();
        var eventId = UUID.fromString(JsonPath.read(eventCreated.getResponse().getContentAsString(), "$.id"));
        var eventUpdatedAt = (String) JsonPath.read(eventCreated.getResponse().getContentAsString(), "$.updatedAt");

        mvc.perform(post("/api/v1/admin/jublawoma/events")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventBody("Bad event", null, "Club", null, LocalDate.now().plusDays(2).toString(),
                                LocalDate.now().toString())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        mvc.perform(get("/api/v1/public/jublawoma/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].title").value("Summer event"));

        mvc.perform(put("/api/v1/admin/jublawoma/events/" + eventId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventUpdateBody("Updated event", "Details", "Hall", null,
                                LocalDate.now().toString(), LocalDate.now().plusDays(1).toString(), eventUpdatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated event"));
        mvc.perform(get("/api/v1/admin/jublawoma/events")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("search", "updated"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));

        var memberCreated = mvc.perform(post("/api/v1/admin/jublawoma/members")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(memberBody("Zoe", imageId, "Leadership", true)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.leadership").value(true))
                .andReturn();
        var memberId = UUID.fromString(JsonPath.read(memberCreated.getResponse().getContentAsString(), "$.id"));
        var memberUpdatedAt = (String) JsonPath.read(memberCreated.getResponse().getContentAsString(), "$.updatedAt");
        mvc.perform(post("/api/v1/admin/jublawoma/members")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(memberBody("Anna", null, "Group", false)))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/v1/public/jublawoma/members"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].name").value("Anna"))
                .andExpect(jsonPath("$.items[1].name").value("Zoe"));
        mvc.perform(put("/api/v1/admin/jublawoma/members/" + memberId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(memberUpdateBody("Zoe Updated", imageId, "Group", false, memberUpdatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Zoe Updated"));
        mvc.perform(get("/api/v1/admin/jublawoma/members")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Anna"))
                .andExpect(jsonPath("$.content[1].name").value("Zoe Updated"));

        mvc.perform(delete("/api/v1/admin/jublawoma/events/" + eventId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/v1/admin/jublawoma/members/" + memberId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/admin/jublawoma/members/" + memberId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void donationItemsCommitmentsDeleteRulesAndPublicAvailability() throws Exception {
        var token = token("manager", "jublawoma.manage");
        var now = OffsetDateTime.now();
        var startsAt = now.minusHours(1).toString();
        var endsAt = now.plusHours(1).toString();

        var donationCreated = mvc.perform(post("/api/v1/admin/jublawoma/donations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(donationBody("Aktion", "Description", "contact@example.test", startsAt, endsAt)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Aktion"))
                .andReturn();
        var donationId = UUID.fromString(JsonPath.read(donationCreated.getResponse().getContentAsString(), "$.id"));

        mvc.perform(post("/api/v1/admin/jublawoma/donation-items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(donationItemBody(donationId, "Mehl", "Bio", "10.00", "0.5", "kg")))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/v1/admin/jublawoma/donation-items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(donationItemBody(donationId, "Zucker", null, "0", "1", "kg")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/admin/jublawoma/donation-items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(donationItemBody(UUID.randomUUID(), "Missing", null, "5", "1", "kg")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));

        mvc.perform(get("/api/v1/admin/jublawoma/donation-items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("donationId", donationId.toString())
                        .param("search", "mehl"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].quantity").value("10.00"))
                .andExpect(jsonPath("$.content[0].step").value("0.5"));
        var itemId = UUID.fromString((String) jdbc.queryForObject(
                "SELECT id::text FROM jublawoma.donation_item WHERE name = 'Mehl'", String.class));

        mvc.perform(get("/api/v1/public/jublawoma/donations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.donation.id").value(donationId.toString()))
                .andExpect(jsonPath("$.items[0].remaining").value("10.00"));

        var itemFetched = mvc.perform(get("/api/v1/admin/jublawoma/donation-items/" + itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        var itemUpdatedAt = (String) JsonPath.read(itemFetched.getResponse().getContentAsString(), "$.updatedAt");
        mvc.perform(put("/api/v1/admin/jublawoma/donation-items/" + itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(donationItemUpdateBody(donationId, "Mehl", "Bio", "8", "0.5", "kg", itemUpdatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value("8"));
        mvc.perform(put("/api/v1/admin/jublawoma/donation-items/" + itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(donationItemUpdateBody(UUID.randomUUID(), "Mehl", "Bio", "8", "0.5", "kg", itemUpdatedAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        var submissionId = UUID.randomUUID();
        mvc.perform(post("/api/v1/public/jublawoma/donation-commitments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "submissionId": "%s",
                                  "donationId": "%s",
                                  "itemId": "%s",
                                  "name": "Anna Muster",
                                  "phone": "+41 79 123 45 67",
                                  "quantity": "2",
                                  "note": "",
                                  "website": ""
                                }
                                """.formatted(submissionId, donationId, itemId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("committed"));
        mvc.perform(get("/api/v1/public/jublawoma/donations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].remaining").value("6"));

        mvc.perform(get("/api/v1/admin/jublawoma/donation-commitments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("donationId", donationId.toString())
                        .param("search", "anna"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].itemQuantity").value("8"))
                .andExpect(jsonPath("$.content[0].quantity").value("2"));
        var commitmentId = UUID.fromString((String) jdbc.queryForObject(
                "SELECT id::text FROM jublawoma.donation_commitment WHERE submission_id = ?",
                String.class, submissionId));
        mvc.perform(get("/api/v1/admin/jublawoma/donation-commitments/" + commitmentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.donationTitle").value("Aktion"));
        mvc.perform(delete("/api/v1/admin/jublawoma/donation-commitments/" + commitmentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/public/jublawoma/donations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].remaining").value("8"));
        mvc.perform(delete("/api/v1/admin/jublawoma/donation-commitments/" + commitmentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());

        // A commitment survives deleting its item and donation as an orphaned snapshot.
        var secondSubmission = UUID.randomUUID();
        mvc.perform(post("/api/v1/public/jublawoma/donation-commitments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "submissionId": "%s",
                                  "donationId": "%s",
                                  "itemId": "%s",
                                  "name": "Second Person",
                                  "phone": "+41 79 000 00 00",
                                  "quantity": "1",
                                  "note": "",
                                  "website": ""
                                }
                                """.formatted(secondSubmission, donationId, itemId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("committed"));
        var secondCommitmentId = UUID.fromString((String) jdbc.queryForObject(
                "SELECT id::text FROM jublawoma.donation_commitment WHERE submission_id = ?",
                String.class, secondSubmission));

        mvc.perform(delete("/api/v1/admin/jublawoma/donation-items/" + itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/v1/admin/jublawoma/donations/" + donationId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/public/jublawoma/donations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.donation").doesNotExist())
                .andExpect(jsonPath("$.items").isEmpty());
        mvc.perform(get("/api/v1/admin/jublawoma/donation-commitments/" + secondCommitmentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.donationId").doesNotExist())
                .andExpect(jsonPath("$.donationItemId").doesNotExist())
                .andExpect(jsonPath("$.itemName").value("Mehl"));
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

    private static String promotionBody(String title,
                                        String description,
                                        String link,
                                        UUID imageId,
                                        String startsAt,
                                        String endsAt) {
        return """
                {
                  "title": "%s",
                  "description": "%s",
                  "link": "%s",
                  "imageId": %s,
                  "startsAt": "%s",
                  "endsAt": "%s"
                }
                """.formatted(title, description, link, jsonString(imageId), startsAt, endsAt);
    }

    private static String promotionUpdateBody(String title,
                                              String description,
                                              String link,
                                              UUID imageId,
                                              String startsAt,
                                              String endsAt,
                                              String updatedAt) {
        return "{\"values\":" + promotionBody(title, description, link, imageId, startsAt, endsAt)
                + ",\"updatedAt\":\"" + updatedAt + "\"}";
    }

    private static String storyBody(String slug,
                                    String title,
                                    String description,
                                    String author,
                                    UUID imageId,
                                    String body,
                                    boolean published,
                                    String publishedOn) {
        return """
                {
                  "slug": "%s",
                  "title": "%s",
                  "description": "%s",
                  "author": "%s",
                  "imageId": %s,
                  "body": "%s",
                  "published": %s,
                  "publishedOn": %s
                }
                """.formatted(slug, title, description, author, jsonString(imageId), body, published,
                jsonString(publishedOn));
    }

    private static String storyUpdateBody(String slug,
                                          String title,
                                          String description,
                                          String author,
                                          UUID imageId,
                                          String body,
                                          boolean published,
                                          String publishedOn,
                                          String updatedAt) {
        return "{\"values\":" + storyBody(slug, title, description, author, imageId, body, published, publishedOn)
                + ",\"updatedAt\":\"" + updatedAt + "\"}";
    }

    private static String storyImageBody(UUID storyId, UUID imageId, String description) {
        return """
                {"storyId":"%s","imageId":"%s","description":"%s"}
                """.formatted(storyId, imageId, description);
    }

    private static String storyImageUpdateBody(UUID storyId, UUID imageId, String description, String updatedAt) {
        return "{\"values\":" + storyImageBody(storyId, imageId, description)
                + ",\"updatedAt\":\"" + updatedAt + "\"}";
    }

    private static String eventBody(String name,
                                    String description,
                                    String location,
                                    UUID imageId,
                                    String startsOn,
                                    String endsOn) {
        return """
                {
                  "name": "%s",
                  "description": %s,
                  "location": "%s",
                  "imageId": %s,
                  "startsOn": "%s",
                  "endsOn": "%s"
                }
                """.formatted(name, jsonString(description), location, jsonString(imageId), startsOn, endsOn);
    }

    private static String eventUpdateBody(String name,
                                          String description,
                                          String location,
                                          UUID imageId,
                                          String startsOn,
                                          String endsOn,
                                          String updatedAt) {
        return "{\"values\":" + eventBody(name, description, location, imageId, startsOn, endsOn)
                + ",\"updatedAt\":\"" + updatedAt + "\"}";
    }

    private static String memberBody(String name, UUID imageId, String groupName, boolean leadership) {
        return """
                {"name":"%s","imageId":%s,"groupName":"%s","leadership":%s}
                """.formatted(name, jsonString(imageId), groupName, leadership);
    }

    private static String memberUpdateBody(String name,
                                           UUID imageId,
                                           String groupName,
                                           boolean leadership,
                                           String updatedAt) {
        return "{\"values\":" + memberBody(name, imageId, groupName, leadership)
                + ",\"updatedAt\":\"" + updatedAt + "\"}";
    }

    private static String donationBody(String title,
                                       String description,
                                       String contact,
                                       String startsAt,
                                       String endsAt) {
        return """
                {
                  "title": "%s",
                  "description": "%s",
                  "contact": "%s",
                  "startsAt": "%s",
                  "endsAt": "%s"
                }
                """.formatted(title, description, contact, startsAt, endsAt);
    }

    private static String donationItemBody(UUID donationId,
                                           String name,
                                           String detail,
                                           String quantity,
                                           String step,
                                           String unit) {
        return """
                {
                  "donationId": "%s",
                  "name": "%s",
                  "detail": %s,
                  "quantity": "%s",
                  "step": "%s",
                  "unit": "%s"
                }
                """.formatted(donationId, name, jsonString(detail), quantity, step, unit);
    }

    private static String donationItemUpdateBody(UUID donationId,
                                                 String name,
                                                 String detail,
                                                 String quantity,
                                                 String step,
                                                 String unit,
                                                 String updatedAt) {
        return "{\"values\":" + donationItemBody(donationId, name, detail, quantity, step, unit)
                + ",\"updatedAt\":\"" + updatedAt + "\"}";
    }

    private static String jsonString(Object value) {
        if (value == null) {
            return "null";
        }
        return "\"" + value.toString().replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
