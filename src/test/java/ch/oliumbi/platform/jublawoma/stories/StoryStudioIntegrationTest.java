package ch.oliumbi.platform.jublawoma.stories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.oliumbi.platform.identity.api.SessionService;
import ch.oliumbi.platform.jublawoma.home.StudioIntegrationSupport;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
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

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class StoryStudioIntegrationTest {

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
    void setUp() {
        StudioIntegrationSupport.cleanAll(jdbc);
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @AfterEach
    void cleanAfter() {
        StudioIntegrationSupport.cleanAll(jdbc);
    }

    @Test
    void storyCrudPublicationConflictAndGalleryCrud() throws Exception {
        var token = token("manager", "jublawoma.manage");
        var coverId = StudioIntegrationSupport.insertImage(jdbc, "jublawoma", true, "Cover alt");
        var galleryId = StudioIntegrationSupport.insertImage(jdbc, "jublawoma", true, "Gallery alt");
        var today = LocalDate.now().toString();

        var created = mvc.perform(post("/api/v1/studio/jublawoma/stories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(storyBody(
                                "my-story", "My Story", "Description", "Author", coverId, "Body", true, today)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("my-story"))
                .andExpect(jsonPath("$.published").value(true))
                .andReturn();
        var storyId = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.id"));
        var updatedAt = (String) JsonPath.read(created.getResponse().getContentAsString(), "$.updatedAt");

        mvc.perform(get("/api/v1/studio/jublawoma/stories/" + storyId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("My Story"));
        mvc.perform(get("/api/v1/public/jublawoma/stories/my-story"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("My Story"));

        mvc.perform(post("/api/v1/studio/jublawoma/stories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                storyBody("my-story", "Duplicate", "Description", "Author", null, "Body", false, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        mvc.perform(post("/api/v1/studio/jublawoma/stories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(storyBody("missing-date", "Title", "Description", "Author", null, "Body", true, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/studio/jublawoma/stories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(storyBody("Bad Slug", "Title", "Description", "Author", null, "Body", false, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        var imageCreated = mvc.perform(post("/api/v1/studio/jublawoma/story-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(storyImageBody(storyId, galleryId, "Gallery description")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").value("Gallery description"))
                .andReturn();
        var imageUpdatedAt = (String) JsonPath.read(imageCreated.getResponse().getContentAsString(), "$.updatedAt");

        mvc.perform(post("/api/v1/studio/jublawoma/story-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(storyImageBody(storyId, galleryId, "Duplicate")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        mvc.perform(get("/api/v1/studio/jublawoma/story-images")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("storyId", storyId.toString())
                        .param("search", "gallery"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].imageId").value(galleryId.toString()));
        mvc.perform(get("/api/v1/studio/jublawoma/story-images").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        mvc.perform(put("/api/v1/studio/jublawoma/story-images/" + storyId + "/" + galleryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(storyImageUpdateBody(storyId, coverId, "Wrong key", imageUpdatedAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(put("/api/v1/studio/jublawoma/story-images/" + storyId + "/" + galleryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(storyImageUpdateBody(storyId, galleryId, "Updated description", imageUpdatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Updated description"));
        mvc.perform(get("/api/v1/studio/jublawoma/story-images/" + storyId + "/" + galleryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Updated description"));
        mvc.perform(get("/api/v1/public/jublawoma/stories/my-story"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gallery[0].id").value(galleryId.toString()))
                .andExpect(jsonPath("$.gallery[0].alt").value("Updated description"));

        mvc.perform(put("/api/v1/studio/jublawoma/stories/" + storyId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(storyUpdateBody(
                                "my-story",
                                "Unpublished",
                                "Description",
                                "Author",
                                coverId,
                                "Body",
                                false,
                                today,
                                updatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.published").value(false));
        mvc.perform(get("/api/v1/public/jublawoma/stories/my-story")).andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/studio/jublawoma/stories/" + storyId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(storyUpdateBody(
                                "my-story",
                                "Stale",
                                "Description",
                                "Author",
                                coverId,
                                "Body",
                                false,
                                today,
                                updatedAt)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));

        mvc.perform(delete("/api/v1/studio/jublawoma/story-images/" + storyId + "/" + galleryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/studio/jublawoma/story-images/" + storyId + "/" + galleryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/studio/jublawoma/stories/" + storyId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM jublawoma.story_image", Integer.class))
                .isZero();
        mvc.perform(get("/api/v1/studio/jublawoma/stories/" + storyId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
    }

    private String token(String name, String... permissions) {
        return StudioIntegrationSupport.token(jdbc, passwords, sessions, name, permissions);
    }

    private static String storyBody(
            String slug,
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
                """.formatted(
                slug, title, description, author, jsonString(imageId), body, published, jsonString(publishedOn));
    }

    private static String storyUpdateBody(
            String slug,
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
        return "{\"values\":" + storyImageBody(storyId, imageId, description) + ",\"updatedAt\":\"" + updatedAt + "\"}";
    }

    private static String jsonString(Object value) {
        return value == null
                ? "null"
                : "\"" + value.toString().replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
