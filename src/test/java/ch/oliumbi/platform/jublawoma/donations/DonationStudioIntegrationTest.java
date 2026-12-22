package ch.oliumbi.platform.jublawoma.donations;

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

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class DonationStudioIntegrationTest {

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
    void donationCrudSearchSortUpdateConflictValidationAndDelete() throws Exception {
        var token = token("manager", "jublawoma.manage");
        var now = OffsetDateTime.now();
        var startsAt = now.minusHours(1).toString();
        var endsAt = now.plusHours(1).toString();

        var created = mvc.perform(post("/api/v1/studio/jublawoma/donations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(donationBody("  Aktion  ", "Description", "contact@example.test", startsAt, endsAt)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Aktion"))
                .andExpect(jsonPath("$.contact").value("contact@example.test"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedAt").isNotEmpty())
                .andReturn();
        var id = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.id"));
        var updatedAt = (String) JsonPath.read(created.getResponse().getContentAsString(), "$.updatedAt");

        mvc.perform(get("/api/v1/studio/jublawoma/donations/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Aktion"));
        mvc.perform(get("/api/v1/public/jublawoma/donations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.donation.title").value("Aktion"));

        mvc.perform(post("/api/v1/studio/jublawoma/donations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(donationBody(
                                "Later donation",
                                "Description",
                                "contact@example.test",
                                now.plusDays(1).toString(),
                                now.plusDays(2).toString())))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/v1/studio/jublawoma/donations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("search", "AKTION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(id.toString()));
        mvc.perform(get("/api/v1/studio/jublawoma/donations").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(2));
        mvc.perform(get("/api/v1/studio/jublawoma/donations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "title,asc")
                        .param("size", "1")
                        .param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Later donation"))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(2));
        mvc.perform(get("/api/v1/studio/jublawoma/donations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "title,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Aktion"))
                .andExpect(jsonPath("$.content[1].title").value("Later donation"));
        mvc.perform(get("/api/v1/studio/jublawoma/donations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "unknown,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(get("/api/v1/studio/jublawoma/donations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("page", "x"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(get("/api/v1/studio/jublawoma/donations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        mvc.perform(post("/api/v1/studio/jublawoma/donations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(donationBody("", "Description", "contact@example.test", startsAt, endsAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"))
                .andExpect(jsonPath("$.error.fields[0].path").value("title"));
        mvc.perform(post("/api/v1/studio/jublawoma/donations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(donationBody("Bad range", "Description", "contact@example.test", endsAt, startsAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/studio/jublawoma/donations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(donationBody("Bad timestamp", "Description", "contact@example.test", "soon", endsAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        mvc.perform(put("/api/v1/studio/jublawoma/donations/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(donationUpdateBody(
                                "", "Description", "contact@example.test", startsAt, endsAt, updatedAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"))
                .andExpect(jsonPath("$.error.fields").isArray());
        mvc.perform(put("/api/v1/studio/jublawoma/donations/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(donationUpdateBody(
                                "Stale",
                                "Description",
                                "contact@example.test",
                                startsAt,
                                endsAt,
                                now.minusDays(1).toString())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));

        var updated = mvc.perform(put("/api/v1/studio/jublawoma/donations/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(donationUpdateBody(
                                "Updated donation",
                                "Description",
                                "contact@example.test",
                                startsAt,
                                endsAt,
                                updatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated donation"))
                .andReturn();
        var newUpdatedAt = (String) JsonPath.read(updated.getResponse().getContentAsString(), "$.updatedAt");
        assertThat(newUpdatedAt).isNotEqualTo(updatedAt);
        mvc.perform(get("/api/v1/public/jublawoma/donations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.donation.title").value("Updated donation"));

        mvc.perform(put("/api/v1/studio/jublawoma/donations/" + UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(donationUpdateBody(
                                "Missing", "Description", "contact@example.test", startsAt, endsAt, newUpdatedAt)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(put("/api/v1/studio/jublawoma/donations/" + UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(donationUpdateBody(
                                "Missing", "Description", "contact@example.test", startsAt, endsAt, "not-a-time")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(get("/api/v1/studio/jublawoma/donations/" + UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());

        mvc.perform(delete("/api/v1/studio/jublawoma/donations/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/studio/jublawoma/donations/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(delete("/api/v1/studio/jublawoma/donations/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    private String token(String name, String... permissions) {
        return StudioIntegrationSupport.token(jdbc, passwords, sessions, name, permissions);
    }

    private static String donationBody(
            String title, String description, String contact, String startsAt, String endsAt) {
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

    private static String donationUpdateBody(
            String title, String description, String contact, String startsAt, String endsAt, String updatedAt) {
        return "{\"values\":" + donationBody(title, description, contact, startsAt, endsAt) + ",\"updatedAt\":\""
                + updatedAt + "\"}";
    }
}
