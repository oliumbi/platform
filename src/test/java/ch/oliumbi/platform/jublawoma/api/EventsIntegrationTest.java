package ch.oliumbi.platform.jublawoma.api;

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

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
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

    private MockMvc mvc;

    @BeforeEach
    void cleanEvents() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        jdbc.update("DELETE FROM jublawoma.event");
        jdbc.update("DELETE FROM jublawoma.promotion");
    }

    @Test
    void publishesTheCodeFirstOpenApiDocument() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/public/jublawoma/events']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/public/jublawoma/home']").exists());
    }

    @Test
    void homeReturnsNextEventAndActivePromotions() throws Exception {
        var now = OffsetDateTime.now();
        insertEvent("Next event", LocalDate.now().plusDays(2), LocalDate.now().plusDays(3), now);
        insertPromotion("Active promotion", now.minusDays(1), now.plusDays(1), now);
        insertPromotion("Expired promotion", now.minusDays(10), now.minusDays(9), now);

        mvc.perform(get("/api/v1/public/jublawoma/home"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nextEvent.title").value("Next event"))
                .andExpect(jsonPath("$.promotions.length()").value(1))
                .andExpect(jsonPath("$.promotions[0].title").value("Active promotion"));
    }

    @Test
    void listsRunningAndUpcomingEventsOrderedByStartDate() throws Exception {
        var now = OffsetDateTime.now();
        insertEvent("Later event", LocalDate.now().plusDays(10), LocalDate.now().plusDays(11), now);
        insertEvent("Running event", LocalDate.now().minusDays(1), LocalDate.now().plusDays(1), now);
        insertEvent("Past event", LocalDate.now().minusDays(10), LocalDate.now().minusDays(9), now);

        mvc.perform(get("/api/v1/public/jublawoma/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].title").value("Running event"))
                .andExpect(jsonPath("$.items[1].title").value("Later event"))
                .andExpect(jsonPath("$.nextPage").doesNotExist());
    }

    private void insertEvent(String name, LocalDate startsOn, LocalDate endsOn, OffsetDateTime now) {
        jdbc.update("""
                INSERT INTO jublawoma.event (id, name, description, location, starts_on, ends_on, created_at, updated_at)
                VALUES (?, ?, NULL, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), name, "Club", startsOn, endsOn, now, now);
    }

    private void insertPromotion(String title, OffsetDateTime startsAt, OffsetDateTime endsAt, OffsetDateTime now) {
        jdbc.update("""
                INSERT INTO jublawoma.promotion (id, title, description, link, starts_at, ends_at, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), title, "Description", "https://example.test", startsAt, endsAt, now, now);
    }
}
