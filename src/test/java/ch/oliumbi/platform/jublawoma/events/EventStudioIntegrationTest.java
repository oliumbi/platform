package ch.oliumbi.platform.jublawoma.events;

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
class EventStudioIntegrationTest {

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
    void eventCrudAffectsPublicRead() throws Exception {
        var token = token("manager", "jublawoma.manage");
        var imageId = StudioIntegrationSupport.insertImage(jdbc, "jublawoma", true, "Event alt");

        var eventCreated = mvc.perform(post("/api/v1/studio/jublawoma/events")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventBody(
                                "Summer event",
                                "Details",
                                "Club",
                                imageId,
                                LocalDate.now().toString(),
                                LocalDate.now().plusDays(1).toString())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Summer event"))
                .andReturn();
        var eventId = UUID.fromString(JsonPath.read(eventCreated.getResponse().getContentAsString(), "$.id"));
        var eventUpdatedAt = (String) JsonPath.read(eventCreated.getResponse().getContentAsString(), "$.updatedAt");

        mvc.perform(post("/api/v1/studio/jublawoma/events")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventBody(
                                "Bad event",
                                null,
                                "Club",
                                null,
                                LocalDate.now().plusDays(2).toString(),
                                LocalDate.now().toString())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        mvc.perform(get("/api/v1/public/jublawoma/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].title").value("Summer event"));

        mvc.perform(put("/api/v1/studio/jublawoma/events/" + eventId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventUpdateBody(
                                "Updated event",
                                "Details",
                                "Hall",
                                null,
                                LocalDate.now().toString(),
                                LocalDate.now().plusDays(1).toString(),
                                eventUpdatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated event"));
        mvc.perform(get("/api/v1/studio/jublawoma/events")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("search", "updated"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));

        mvc.perform(delete("/api/v1/studio/jublawoma/events/" + eventId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/studio/jublawoma/events/" + eventId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    private String token(String name, String... permissions) {
        return StudioIntegrationSupport.token(jdbc, passwords, sessions, name, permissions);
    }

    private static String eventBody(
            String name, String description, String location, UUID imageId, String startsOn, String endsOn) {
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

    private static String eventUpdateBody(
            String name,
            String description,
            String location,
            UUID imageId,
            String startsOn,
            String endsOn,
            String updatedAt) {
        return "{\"values\":" + eventBody(name, description, location, imageId, startsOn, endsOn) + ",\"updatedAt\":\""
                + updatedAt + "\"}";
    }

    private static String jsonString(Object value) {
        return value == null
                ? "null"
                : "\"" + value.toString().replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
