package ch.oliumbi.platform.unclet.showcases;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class ShowcasesIntegrationTest {

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        ch.oliumbi.platform.unclet.service.UncletIntegrationSupport.configureDatabase(registry);
    }

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @BeforeEach
    void clean() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        ch.oliumbi.platform.unclet.service.UncletIntegrationSupport.clean(jdbc);
    }

    @Test
    void showcasesListOnlyPublishedVisibleAndExposeExcerptAndImage() throws Exception {
        var now = OffsetDateTime.now();
        var imageId = insertImage("Showcase alt", true);
        insertShowcase(
                "published-showcase",
                "Published",
                LocalDate.now().minusDays(1),
                true,
                imageId,
                "**Bold** body text",
                now);
        insertShowcase("draft-showcase", "Draft", LocalDate.now().minusDays(1), false, null, "draft", now);
        insertShowcase("future-showcase", "Future", LocalDate.now().plusDays(1), true, null, "future", now);

        mvc.perform(get("/api/v1/public/unclet/showcases"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].slug").value("published-showcase"))
                .andExpect(jsonPath("$.items[0].excerpt").value("Bold body text"))
                .andExpect(jsonPath("$.items[0].image.alt").value("Showcase alt"));
    }

    @Test
    void showcaseDetailReturnsGalleryWithoutCoverImage() throws Exception {
        var now = OffsetDateTime.now();
        var coverId = insertImage("Cover alt", true);
        var galleryId = insertImage("Gallery alt", true);
        var showcaseId = insertShowcase("detail-showcase", "Detail", LocalDate.now(), true, coverId, "Body", now);
        insertShowcaseImage(showcaseId, galleryId, "Gallery description", now);

        mvc.perform(get("/api/v1/public/unclet/showcases/detail-showcase"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Detail"))
                .andExpect(jsonPath("$.image.alt").value("Cover alt"))
                .andExpect(jsonPath("$.gallery.length()").value(1))
                .andExpect(jsonPath("$.gallery[0].id").value(galleryId.toString()))
                .andExpect(jsonPath("$.gallery[0].alt").value("Gallery description"));

        mvc.perform(get("/api/v1/public/unclet/showcases/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
    }

    @Test
    void showcaseDetailHidesNonPublicGalleryImagesAndNegativePagesAreRejected() throws Exception {
        var now = OffsetDateTime.now();
        var coverId = insertImage("Cover alt", true);
        var publicGalleryId = insertImage("Public gallery", true);
        var privateGalleryId = insertImage("Private gallery", false);
        var showcaseId = insertShowcase("filtered-showcase", "Filtered", LocalDate.now(), true, coverId, "Body", now);
        insertShowcaseImage(showcaseId, publicGalleryId, "Public description", now);
        insertShowcaseImage(showcaseId, privateGalleryId, "Private description", now);

        mvc.perform(get("/api/v1/public/unclet/showcases/filtered-showcase"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gallery.length()").value(1))
                .andExpect(jsonPath("$.gallery[0].id").value(publicGalleryId.toString()));

        mvc.perform(get("/api/v1/public/unclet/showcases").param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(get("/api/v1/public/unclet/reviews").param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
    }

    @Test
    void showcaseDetailWithoutBodyOrImageUsesEmptyDefaults() throws Exception {
        insertShowcase("plain-showcase", "Plain", LocalDate.now(), true, null, null, OffsetDateTime.now());

        mvc.perform(get("/api/v1/public/unclet/showcases/plain-showcase"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.body").value(""))
                .andExpect(jsonPath("$.image").doesNotExist());
    }

    @Test
    void showcasesPaginateAndExposeNextPage() throws Exception {
        var now = OffsetDateTime.now();
        for (var index = 0; index < 31; index++) {
            insertShowcase("showcase-" + index, "Showcase " + index, LocalDate.now(), true, null, "Body", now);
        }

        mvc.perform(get("/api/v1/public/unclet/showcases"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(30))
                .andExpect(jsonPath("$.nextPage").value(1));
        mvc.perform(get("/api/v1/public/unclet/showcases").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.nextPage").doesNotExist());
    }

    private UUID insertImage(String alt, boolean publicVisible) {
        return ch.oliumbi.platform.unclet.service.UncletIntegrationSupport.insertImage(
                jdbc, "unclet", publicVisible, alt);
    }

    private UUID insertShowcase(
            String slug,
            String title,
            LocalDate publishedOn,
            boolean published,
            UUID imageId,
            String body,
            OffsetDateTime now) {
        var id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO unclet.showcase (id, slug, title, location, guest_count, image_id, published, published_on, body, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, id, slug, title, "Location", 12, imageId, published, publishedOn, body, now, now);
        return id;
    }

    private void insertShowcaseImage(UUID showcaseId, UUID imageId, String description, OffsetDateTime now) {
        jdbc.update("""
                INSERT INTO unclet.showcase_image (showcase_id, image_id, description, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?)
                """, showcaseId, imageId, description, now, now);
    }
}
