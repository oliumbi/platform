package ch.oliumbi.platform.zelglihof.publicread;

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

@SpringBootTest(properties = {
        "ZELGLIHOF_PUBLIC_URL=https://zelglihof.test",
        "messaging.worker.initial-delay-ms=3600000"
})
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class PublicReadIntegrationTest {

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

    private MockMvc mvc;

    @BeforeEach
    void clean() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        jdbc.update("DELETE FROM queue.message");
        jdbc.update("DELETE FROM studio.notification");
        jdbc.update("DELETE FROM studio.account_notification");
        jdbc.update("DELETE FROM zelglihof.product_reservation");
        jdbc.update("DELETE FROM zelglihof.product_variant");
        jdbc.update("DELETE FROM zelglihof.product");
        jdbc.update("DELETE FROM zelglihof.article_image");
        jdbc.update("DELETE FROM zelglihof.article");
        jdbc.update("DELETE FROM zelglihof.promotion");
        jdbc.update("DELETE FROM assets.image WHERE site = 'zelglihof'");
    }

    @Test
    void listsVisibleProductsWithAvailabilityImagesAndVariantStock() throws Exception {
        var now = OffsetDateTime.now();
        var cover = insertImage("Hofkiste alt", true);
        var hidden = insertImage("Hidden alt", false);
        var openId = insertProduct("Hofkiste", true, true, null, null, null, cover, now.minusMinutes(1));
        var inStock = insertVariant(openId, "Klein", 5, cover, now.minusSeconds(1));
        var soldOutVariant = insertVariant(openId, "Gross", 0, hidden, now);

        var offSeasonId = insertProduct("Saisonkiste", true, true, now.plusDays(1), now.plusDays(3), null, null, now.minusMinutes(2));
        insertVariant(offSeasonId, "Klein", 5, null, now);

        var farmShopId = insertProduct("Hofladen", true, false, null, null, null, null, now.minusMinutes(3));
        insertVariant(farmShopId, "Stueck", 2, null, now);

        var soldOutId = insertProduct("Ausverkauft", true, true, null, null, null, null, now.minusMinutes(4));
        insertVariant(soldOutId, "Klein", 0, null, now);

        var untrackedId = insertProduct("Unbegrenzt", true, true, null, null, null, null, now.minusMinutes(5));
        insertVariant(untrackedId, "Kiste", null, null, now);

        insertProduct("Versteckt", false, true, null, null, null, null, now.minusMinutes(6));
        insertProduct("Archiviert", true, true, null, null, now.minusDays(1), null, now.minusMinutes(7));

        mvc.perform(get("/api/v1/public/zelglihof/products").param("page", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nextPage").doesNotExist())
                .andExpect(jsonPath("$.items.length()").value(5))
                .andExpect(jsonPath("$.items[0].id").value(openId.toString()))
                .andExpect(jsonPath("$.items[0].name").value("Hofkiste"))
                .andExpect(jsonPath("$.items[0].image.alt").value("Hofkiste alt"))
                .andExpect(jsonPath("$.items[0].availability.state").value("reservation-open"))
                .andExpect(jsonPath("$.items[0].availability.labelKey").value("zelglihof_availability_reservation_open"))
                .andExpect(jsonPath("$.items[0].variants.length()").value(2))
                .andExpect(jsonPath("$.items[0].variants[0].name").value("Klein"))
                .andExpect(jsonPath("$.items[0].variants[0].stock.state").value("in-stock"))
                .andExpect(jsonPath("$.items[0].variants[0].stock.remaining").value(5))
                .andExpect(jsonPath("$.items[0].variants[0].stock.labelKey").value("zelglihof_variant_stock_remaining"))
                .andExpect(jsonPath("$.items[0].variants[1].name").value("Gross"))
                .andExpect(jsonPath("$.items[0].variants[1].stock.state").value("sold-out"))
                .andExpect(jsonPath("$.items[0].variants[1].stock.remaining").value(0))
                .andExpect(jsonPath("$.items[0].variants[1].stock.labelKey").value("zelglihof_availability_sold_out"))
                .andExpect(jsonPath("$.items[0].variants[1].image").doesNotExist())
                .andExpect(jsonPath("$.items[1].availability.state").value("off-season"))
                .andExpect(jsonPath("$.items[2].availability.state").value("farm-shop"))
                .andExpect(jsonPath("$.items[3].availability.state").value("sold-out"))
                .andExpect(jsonPath("$.items[4].availability.state").value("reservation-open"))
                .andExpect(jsonPath("$.items[4].variants[0].stock.state").value("untracked"))
                .andExpect(jsonPath("$.items[4].variants[0].stock.remaining").doesNotExist());

        mvc.perform(get("/api/v1/public/zelglihof/products").param("page", "0").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.nextPage").value(1));
        mvc.perform(get("/api/v1/public/zelglihof/products").param("page", "2").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.nextPage").doesNotExist());

        mvc.perform(get("/api/v1/public/zelglihof/products/{id}", openId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(openId.toString()))
                .andExpect(jsonPath("$.body").value("Inhalt"))
                .andExpect(jsonPath("$.image.alt").value("Hofkiste alt"))
                .andExpect(jsonPath("$.variants[0].id").value(inStock.toString()))
                .andExpect(jsonPath("$.variants[1].id").value(soldOutVariant.toString()))
                .andExpect(jsonPath("$.variants[1].image").doesNotExist());

        var hiddenImageProduct = insertProduct("Bild versteckt", true, true, null, null, null, hidden, now.minusMinutes(8));
        mvc.perform(get("/api/v1/public/zelglihof/products/{id}", hiddenImageProduct))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.image").doesNotExist());

        mvc.perform(get("/api/v1/public/zelglihof/products/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
    }

    @Test
    void promotionsReturnOnlyActiveWindowNewestFirstWithPublicImage() throws Exception {
        var now = OffsetDateTime.now();
        var image = insertImage("Aktion alt", true);
        var hidden = insertImage("Hidden", false);
        var older = insertPromotion("Aeltere Aktion", now.minusDays(1), now.plusDays(1), image, now.minusMinutes(2));
        var newer = insertPromotion("Neuere Aktion", now.minusHours(1), now.plusDays(2), hidden, now.minusMinutes(1));
        insertPromotion("Abgelaufen", now.minusDays(2), now.minusHours(1), image, now);
        insertPromotion("Zukuenftig", now.plusHours(1), now.plusDays(2), image, now);

        mvc.perform(get("/api/v1/public/zelglihof/promotions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].id").value(newer.toString()))
                .andExpect(jsonPath("$.items[0].title").value("Neuere Aktion"))
                .andExpect(jsonPath("$.items[0].image").doesNotExist())
                .andExpect(jsonPath("$.items[1].id").value(older.toString()))
                .andExpect(jsonPath("$.items[1].image.alt").value("Aktion alt"));
    }

    @Test
    void latestListsPublishedArticlesAndDetailFiltersGalleryImages() throws Exception {
        var now = OffsetDateTime.now();
        var cover = insertImage("Cover alt", true);
        var galleryVisible = insertImage("Galerie sichtbar", true);
        var galleryHidden = insertImage("Galerie versteckt", false);
        var publishedId = insertArticle("first-update", "Erstes Update", LocalDate.now().minusDays(1), true, cover, now.minusMinutes(2));
        insertArticle("draft-update", "Entwurf", LocalDate.now().minusDays(1), false, cover, now);
        insertArticle("future-update", "Zukunft", LocalDate.now().plusDays(1), true, cover, now);
        insertArticle("undated-update", "Ohne Datum", null, true, cover, now);
        insertArticleImage(publishedId, galleryVisible, "Beschreibung sichtbar", now);
        insertArticleImage(publishedId, galleryHidden, "Beschreibung versteckt", now.plusSeconds(1));

        mvc.perform(get("/api/v1/public/zelglihof/latest").param("page", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].slug").value("first-update"))
                .andExpect(jsonPath("$.items[0].image.alt").value("Cover alt"))
                .andExpect(jsonPath("$.items[0].publishedOn").value(LocalDate.now().minusDays(1).toString()));

        mvc.perform(get("/api/v1/public/zelglihof/latest/first-update"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value("first-update"))
                .andExpect(jsonPath("$.body").value("Artikelinhalt"))
                .andExpect(jsonPath("$.image.alt").value("Cover alt"))
                .andExpect(jsonPath("$.gallery.length()").value(1))
                .andExpect(jsonPath("$.gallery[0].id").value(galleryVisible.toString()))
                .andExpect(jsonPath("$.gallery[0].description").value("Beschreibung sichtbar"));

        mvc.perform(get("/api/v1/public/zelglihof/latest/draft-update"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(get("/api/v1/public/zelglihof/latest/missing"))
                .andExpect(status().isNotFound());
    }

    private UUID insertImage(String alt, boolean visible) {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO assets.image (id, site, "public", alt, created_at, updated_at)
                VALUES (?, 'zelglihof', ?, ?, ?, ?)
                """, id, visible, alt, now, now);
        return id;
    }

    private UUID insertProduct(String name,
                               boolean visible,
                               boolean reservable,
                               OffsetDateTime startsAt,
                               OffsetDateTime endsAt,
                               OffsetDateTime archivedAt,
                               UUID imageId,
                               OffsetDateTime createdAt) {
        var id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO zelglihof.product (
                    id, name, description, body, image_id, visible, reservable,
                    starts_at, ends_at, archived_at, created_at, updated_at
                )
                VALUES (?, ?, 'Beschreibung', 'Inhalt', ?, ?, ?, ?, ?, ?, ?, ?)
                """, id, name, imageId, visible, reservable, startsAt, endsAt, archivedAt, createdAt, createdAt);
        return id;
    }

    private UUID insertVariant(UUID productId, String name, Integer quantity, UUID imageId, OffsetDateTime now) {
        var id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO zelglihof.product_variant (
                    id, product_id, name, description, image_id, price, quantity, created_at, updated_at
                )
                VALUES (?, ?, ?, 'Variante', ?, 'CHF 20.00', ?, ?, ?)
                """, id, productId, name, imageId, quantity, now, now);
        return id;
    }

    private UUID insertPromotion(String title,
                                 OffsetDateTime startsAt,
                                 OffsetDateTime endsAt,
                                 UUID imageId,
                                 OffsetDateTime createdAt) {
        var id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO zelglihof.promotion (
                    id, title, description, link, image_id, starts_at, ends_at, created_at, updated_at
                )
                VALUES (?, ?, 'Beschreibung', '/aktion', ?, ?, ?, ?, ?)
                """, id, title, imageId, startsAt, endsAt, createdAt, createdAt);
        return id;
    }

    private UUID insertArticle(String slug,
                               String title,
                               LocalDate publishedOn,
                               boolean published,
                               UUID imageId,
                               OffsetDateTime createdAt) {
        var id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO zelglihof.article (
                    id, slug, title, description, image_id, body, published, published_on, created_at, updated_at
                )
                VALUES (?, ?, ?, 'Beschreibung', ?, 'Artikelinhalt', ?, ?, ?, ?)
                """, id, slug, title, imageId, published, publishedOn, createdAt, createdAt);
        return id;
    }

    private void insertArticleImage(UUID articleId, UUID imageId, String description, OffsetDateTime createdAt) {
        jdbc.update("""
                INSERT INTO zelglihof.article_image (article_id, image_id, description, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?)
                """, articleId, imageId, description, createdAt, createdAt);
    }
}
