package ch.oliumbi.platform.jublawoma.donations;

import ch.oliumbi.platform.jublawoma.home.StudioIntegrationSupport;
import ch.oliumbi.platform.identity.api.SessionService;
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
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class DonationItemStudioIntegrationTest {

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
    void donationItemCrudSearchSortValidationConflictAndDelete() throws Exception {
        var token = token("manager", "jublawoma.manage");
        var now = OffsetDateTime.now();
        var donationId = createDonation(token, now);

        var created = mvc.perform(post("/api/v1/studio/jublawoma/donation-items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(itemBody(donationId, "Mehl", "Bio", "10.00", "0.5", "kg")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Mehl"))
                .andExpect(jsonPath("$.quantity").value("10.00"))
                .andExpect(jsonPath("$.step").value("0.5"))
                .andReturn();
        var itemId = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.id"));
        var updatedAt = (String) JsonPath.read(created.getResponse().getContentAsString(), "$.updatedAt");

        mvc.perform(post("/api/v1/studio/jublawoma/donation-items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(itemBody(donationId, "Apfel", null, "5", "1", "Stk")))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/v1/studio/jublawoma/donation-items/" + itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Mehl"));
        mvc.perform(get("/api/v1/studio/jublawoma/donation-items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("donationId", donationId.toString())
                        .param("search", "MEHL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(itemId.toString()));
        mvc.perform(get("/api/v1/studio/jublawoma/donation-items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("donationId", donationId.toString())
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Apfel"))
                .andExpect(jsonPath("$.content[1].name").value("Mehl"));
        mvc.perform(get("/api/v1/studio/jublawoma/donation-items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(get("/api/v1/studio/jublawoma/donation-items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("donationId", donationId.toString())
                        .param("sort", "unknown,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        mvc.perform(post("/api/v1/studio/jublawoma/donation-items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(itemBody(donationId, "Zero", null, "0", "1", "kg")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/studio/jublawoma/donation-items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(itemBody(donationId, "Negative", null, "5", "-1", "kg")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/studio/jublawoma/donation-items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(itemBody(UUID.randomUUID(), "Missing", null, "5", "1", "kg")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));

        var updated = mvc.perform(put("/api/v1/studio/jublawoma/donation-items/" + itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(itemUpdateBody(donationId, "Mehl", "Bio", "8", "0.5", "kg", updatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value("8"))
                .andReturn();
        var newUpdatedAt = (String) JsonPath.read(updated.getResponse().getContentAsString(), "$.updatedAt");
        assertThat(newUpdatedAt).isNotEqualTo(updatedAt);

        mvc.perform(put("/api/v1/studio/jublawoma/donation-items/" + itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(itemUpdateBody(donationId, "Stale", "Bio", "8", "0.5", "kg", updatedAt)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        mvc.perform(put("/api/v1/studio/jublawoma/donation-items/" + itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(itemUpdateBody(UUID.randomUUID(), "Mehl", "Bio", "8", "0.5", "kg", newUpdatedAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(put("/api/v1/studio/jublawoma/donation-items/" + UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(itemUpdateBody(donationId, "Missing", "Bio", "8", "0.5", "kg", newUpdatedAt)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/studio/jublawoma/donation-items/" + UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());

        mvc.perform(delete("/api/v1/studio/jublawoma/donation-items/" + itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/studio/jublawoma/donation-items/" + itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/studio/jublawoma/donation-items/" + itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    private UUID createDonation(String token, OffsetDateTime now) throws Exception {
        var response = mvc.perform(post("/api/v1/studio/jublawoma/donations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(donationBody("Aktion", "Description", "contact@example.test",
                                now.minusHours(1).toString(), now.plusHours(1).toString())))
                .andExpect(status().isCreated())
                .andReturn();
        return UUID.fromString(JsonPath.read(response.getResponse().getContentAsString(), "$.id"));
    }

    private String token(String name, String... permissions) {
        return StudioIntegrationSupport.token(jdbc, passwords, sessions, name, permissions);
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

    private static String itemBody(UUID donationId,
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

    private static String itemUpdateBody(UUID donationId,
                                         String name,
                                         String detail,
                                         String quantity,
                                         String step,
                                         String unit,
                                         String updatedAt) {
        return "{\"values\":" + itemBody(donationId, name, detail, quantity, step, unit)
                + ",\"updatedAt\":\"" + updatedAt + "\"}";
    }

    private static String jsonString(Object value) {
        return value == null ? "null" : "\"" + value.toString().replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
