package ch.oliumbi.platform.jublawoma.events;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.oliumbi.platform.assets.api.AssetsService;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(properties = "springdoc.api-docs.enabled=true")
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class EventsIntegrationTest {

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
    private AssetsService assets;

    private MockMvc mvc;

    @BeforeEach
    void cleanEvents() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        jdbc.update("DELETE FROM jublawoma.event");
        jdbc.update("DELETE FROM jublawoma.promotion");
        jdbc.update("DELETE FROM jublawoma.member");
        jdbc.update("DELETE FROM jublawoma.story");
    }

    @Test
    void publicImagesExposeAltTextAndHidePrivateImages() {
        var publicId = insertImage("Public alt", true);
        var privateId = insertImage("Private alt", false);

        var images = assets.publicImages(java.util.List.of(publicId, privateId));

        org.assertj.core.api.Assertions.assertThat(images).containsOnlyKeys(publicId);
        org.assertj.core.api.Assertions.assertThat(images.get(publicId).alt()).isEqualTo("Public alt");
    }

    @Test
    void publishesTheCodeFirstOpenApiDocument() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.paths['/api/v1/public/jublawoma/events']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/public/jublawoma/home']").exists())
                .andExpect(
                        jsonPath("$.paths['/api/v1/public/jublawoma/members']").exists())
                .andExpect(
                        jsonPath("$.paths['/api/v1/public/jublawoma/stories']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/public/jublawoma/stories/{slug}']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/public/jublawoma/donations']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/public/jublawoma/donation-commitments']")
                        .exists());
    }

    @Test
    void membersAreOrderedByNameWithPublicImages() throws Exception {
        var imageId = insertImage("Member alt", true);
        insertMember("Zoe", true, imageId);
        insertMember("Anna", false, null);

        mvc.perform(get("/api/v1/public/jublawoma/members"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].name").value("Anna"))
                .andExpect(jsonPath("$.items[0].leadership").value(false))
                .andExpect(jsonPath("$.items[1].name").value("Zoe"))
                .andExpect(jsonPath("$.items[1].leadership").value(true))
                .andExpect(jsonPath("$.items[1].image.alt").value("Member alt"));
    }

    @Test
    void storiesExposeOnlyPublishedStoriesWithPublishedOnNotInTheFuture() throws Exception {
        var imageId = insertImage("Story alt", true);
        insertStory("published-story", "Published", LocalDate.now().minusDays(1), true, imageId);
        insertStory("draft-story", "Draft", LocalDate.now().minusDays(1), false, null);
        insertStory("future-story", "Future", LocalDate.now().plusDays(1), true, null);

        mvc.perform(get("/api/v1/public/jublawoma/stories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].slug").value("published-story"))
                .andExpect(jsonPath("$.items[0].image.alt").value("Story alt"));
    }

    @Test
    void storyDetailReturnsBodyAuthorCoverAndPublicGallery() throws Exception {
        var now = OffsetDateTime.now();
        var coverId = insertImage("Cover alt", true);
        var galleryId = insertImage("Gallery canonical alt", true);
        var privateGalleryId = insertImage("Private gallery alt", false);
        var secondGalleryId = insertImage("Second gallery alt", true);
        var storyId = insertStory("detail-story", "Detail", LocalDate.now(), true, coverId);
        insertStoryImage(storyId, coverId, "Cover description", now.minusMinutes(4));
        insertStoryImage(storyId, galleryId, "Gallery description", now.minusMinutes(3));
        insertStoryImage(storyId, privateGalleryId, "Private description", now.minusMinutes(2));
        insertStoryImage(storyId, secondGalleryId, "Second description", now.minusMinutes(1));

        mvc.perform(get("/api/v1/public/jublawoma/stories/detail-story"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value("detail-story"))
                .andExpect(jsonPath("$.title").value("Detail"))
                .andExpect(jsonPath("$.body").value("Body"))
                .andExpect(jsonPath("$.author").value("Author"))
                .andExpect(jsonPath("$.image.id").value(coverId.toString()))
                .andExpect(jsonPath("$.image.alt").value("Cover alt"))
                .andExpect(jsonPath("$.gallery.length()").value(2))
                .andExpect(jsonPath("$.gallery[0].id").value(galleryId.toString()))
                .andExpect(jsonPath("$.gallery[0].alt").value("Gallery description"))
                .andExpect(jsonPath("$.gallery[1].id").value(secondGalleryId.toString()))
                .andExpect(jsonPath("$.gallery[1].alt").value("Second description"));
    }

    @Test
    void storyDetailFallsBackToFirstPublicGalleryImageAndHidesNonPublicImages() throws Exception {
        var now = OffsetDateTime.now();
        var privateCoverId = insertImage("Private cover alt", false);
        var galleryId = insertImage("Gallery canonical alt", true);
        var secondGalleryId = insertImage("Second gallery alt", true);
        var storyId = insertStory("fallback-story", "Fallback", LocalDate.now(), true, privateCoverId);
        insertStoryImage(storyId, galleryId, "First gallery description", now.minusMinutes(2));
        insertStoryImage(storyId, secondGalleryId, "Second gallery description", now.minusMinutes(1));

        mvc.perform(get("/api/v1/public/jublawoma/stories/fallback-story"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.image.id").value(galleryId.toString()))
                .andExpect(jsonPath("$.image.alt").value("First gallery description"))
                .andExpect(jsonPath("$.gallery.length()").value(1))
                .andExpect(jsonPath("$.gallery[0].id").value(secondGalleryId.toString()))
                .andExpect(jsonPath("$.gallery[0].alt").value("Second gallery description"));

        var hiddenStoryId = insertStory("hidden-images", "Hidden", LocalDate.now(), true, privateCoverId);
        insertStoryImage(hiddenStoryId, privateCoverId, "Hidden description", now);

        mvc.perform(get("/api/v1/public/jublawoma/stories/hidden-images"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.image").doesNotExist())
                .andExpect(jsonPath("$.gallery").isEmpty());
    }

    @Test
    void storyDetailRejectsDraftFutureAndMissingStories() throws Exception {
        insertStory("draft-story", "Draft", LocalDate.now().minusDays(1), false, null);
        insertStory("future-story", "Future", LocalDate.now().plusDays(1), true, null);

        for (var slug : java.util.List.of("draft-story", "future-story", "missing-story")) {
            mvc.perform(get("/api/v1/public/jublawoma/stories/" + slug))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        }
    }

    @Test
    void homeReturnsNextEventAndActivePromotionsWithPublicImages() throws Exception {
        var now = OffsetDateTime.now();
        var imageId = insertImage("Image alt", true);
        insertEvent("Next event", LocalDate.now().plusDays(2), LocalDate.now().plusDays(3), now, imageId);
        insertPromotion("Active promotion", now.minusDays(1), now.plusDays(1), now, imageId);
        insertPromotion("Expired promotion", now.minusDays(10), now.minusDays(9), now, null);

        mvc.perform(get("/api/v1/public/jublawoma/home"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nextEvent.title").value("Next event"))
                .andExpect(jsonPath("$.nextEvent.image.id").value(imageId.toString()))
                .andExpect(jsonPath("$.nextEvent.image.alt").value("Image alt"))
                .andExpect(jsonPath("$.promotions.length()").value(1))
                .andExpect(jsonPath("$.promotions[0].title").value("Active promotion"))
                .andExpect(jsonPath("$.promotions[0].image.alt").value("Image alt"));
    }

    @Test
    void listsRunningAndUpcomingEventsOrderedByStartDate() throws Exception {
        var now = OffsetDateTime.now();
        insertEvent("Later event", LocalDate.now().plusDays(10), LocalDate.now().plusDays(11), now, null);
        insertEvent(
                "Running event", LocalDate.now().minusDays(1), LocalDate.now().plusDays(1), now, null);
        insertEvent("Past event", LocalDate.now().minusDays(10), LocalDate.now().minusDays(9), now, null);

        mvc.perform(get("/api/v1/public/jublawoma/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].title").value("Running event"))
                .andExpect(jsonPath("$.items[1].title").value("Later event"))
                .andExpect(jsonPath("$.nextPage").doesNotExist());
    }

    private UUID insertImage(String alt, boolean publicVisible) {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO assets.image (id, site, "public", alt, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, id, "jublawoma", publicVisible, alt, now, now);
        return id;
    }

    private void insertEvent(String name, LocalDate startsOn, LocalDate endsOn, OffsetDateTime now, UUID imageId) {
        jdbc.update("""
                INSERT INTO jublawoma.event (id, name, description, location, image_id, starts_on, ends_on, created_at, updated_at)
                VALUES (?, ?, NULL, ?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), name, "Club", imageId, startsOn, endsOn, now, now);
    }

    private void insertPromotion(
            String title, OffsetDateTime startsAt, OffsetDateTime endsAt, OffsetDateTime now, UUID imageId) {
        jdbc.update(
                """
                INSERT INTO jublawoma.promotion (id, title, description, link, image_id, starts_at, ends_at, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                UUID.randomUUID(),
                title,
                "Description",
                "https://example.test",
                imageId,
                startsAt,
                endsAt,
                now,
                now);
    }

    private void insertMember(String name, boolean leadership, UUID imageId) {
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO jublawoma.member (id, name, leadership, image_id, group_name, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), name, leadership, imageId, "Group", now, now);
    }

    private UUID insertStory(String slug, String title, LocalDate publishedOn, boolean published, UUID imageId) {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO jublawoma.story (id, slug, title, description, author, image_id, body, published, published_on, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, id, slug, title, "Description", "Author", imageId, "Body", published, publishedOn, now, now);
        return id;
    }

    private void insertStoryImage(UUID storyId, UUID imageId, String description, OffsetDateTime createdAt) {
        jdbc.update("""
                INSERT INTO jublawoma.story_image (story_id, image_id, description, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?)
                """, storyId, imageId, description, createdAt, createdAt);
    }
}
