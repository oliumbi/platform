package ch.oliumbi.platform.unclet.api;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class UncleTIntegrationTest {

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
    void clean() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        jdbc.update("DELETE FROM unclet.showcase_image");
        jdbc.update("DELETE FROM unclet.showcase");
        jdbc.update("DELETE FROM unclet.review");
    }

    @Test
    void showcasesListOnlyPublishedVisibleAndExposeExcerptAndImage() throws Exception {
        var now = OffsetDateTime.now();
        var imageId = insertImage("Showcase alt", true);
        insertShowcase("published-showcase", "Published", LocalDate.now().minusDays(1), true, imageId, "**Bold** body text", now);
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
    void reviewsExposeOnlyVisibleRows() throws Exception {
        var now = OffsetDateTime.now();
        insertReview("Visible", 5, true, now.minusDays(1));
        insertReview("Hidden", 1, false, now);

        mvc.perform(get("/api/v1/public/unclet/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].name").value("Visible"))
                .andExpect(jsonPath("$.items[0].stars").value(5));
    }

    private UUID insertImage(String alt, boolean publicVisible) {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO assets.image (id, site, "public", alt, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, id, "unclet", publicVisible, alt, now, now);
        return id;
    }

    private UUID insertShowcase(String slug, String title, LocalDate publishedOn, boolean published, UUID imageId, String body, OffsetDateTime now) {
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

    private void insertReview(String name, int stars, boolean visible, OffsetDateTime createdAt) {
        jdbc.update("""
                INSERT INTO unclet.review (id, stars, name, description, visible, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), stars, name, "Review text", visible, createdAt, createdAt);
    }
}
