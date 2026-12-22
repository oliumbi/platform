package ch.oliumbi.platform.unclet.reviews;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
class ReviewsIntegrationTest {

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

    @Test
    void reviewsSortByCreationAndPaginate() throws Exception {
        var now = OffsetDateTime.now();
        for (var index = 0; index < 31; index++) {
            insertReview("Guest " + index, 5, true, now.minusMinutes(index));
        }

        mvc.perform(get("/api/v1/public/unclet/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(30))
                .andExpect(jsonPath("$.items[0].name").value("Guest 0"))
                .andExpect(jsonPath("$.nextPage").value(1));
        mvc.perform(get("/api/v1/public/unclet/reviews").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.nextPage").doesNotExist());
    }

    private void insertReview(String name, int stars, boolean visible, OffsetDateTime createdAt) {
        jdbc.update("""
                INSERT INTO unclet.review (id, stars, name, description, visible, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), stars, name, "Review text", visible, createdAt, createdAt);
    }
}
