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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class DonationCommitmentStudioIntegrationTest {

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
    void donationItemsCommitmentsDeleteRulesAndPublicAvailability() throws Exception {
        var token = token("manager", "jublawoma.manage");
        var now = OffsetDateTime.now();
        var startsAt = now.minusHours(1).toString();
        var endsAt = now.plusHours(1).toString();

        var donationCreated = mvc.perform(post("/api/v1/studio/jublawoma/donations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(donationBody("Aktion", "Description", "contact@example.test", startsAt, endsAt)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Aktion"))
                .andReturn();
        var donationId = UUID.fromString(JsonPath.read(donationCreated.getResponse().getContentAsString(), "$.id"));

        mvc.perform(post("/api/v1/studio/jublawoma/donation-items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(donationItemBody(donationId, "Mehl", "Bio", "10.00", "0.5", "kg")))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/v1/studio/jublawoma/donation-items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(donationItemBody(donationId, "Zucker", null, "0", "1", "kg")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/studio/jublawoma/donation-items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(donationItemBody(UUID.randomUUID(), "Missing", null, "5", "1", "kg")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));

        mvc.perform(get("/api/v1/studio/jublawoma/donation-items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("donationId", donationId.toString())
                        .param("search", "mehl"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].quantity").value("10.00"))
                .andExpect(jsonPath("$.content[0].step").value("0.5"));
        var itemId = UUID.fromString((String) jdbc.queryForObject(
                "SELECT id::text FROM jublawoma.donation_item WHERE name = 'Mehl'", String.class));

        mvc.perform(get("/api/v1/public/jublawoma/donations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.donation.id").value(donationId.toString()))
                .andExpect(jsonPath("$.items[0].remaining").value("10.00"));

        var itemFetched = mvc.perform(get("/api/v1/studio/jublawoma/donation-items/" + itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        var itemUpdatedAt = (String) JsonPath.read(itemFetched.getResponse().getContentAsString(), "$.updatedAt");
        mvc.perform(put("/api/v1/studio/jublawoma/donation-items/" + itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(donationItemUpdateBody(donationId, "Mehl", "Bio", "8", "0.5", "kg", itemUpdatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value("8"));
        mvc.perform(put("/api/v1/studio/jublawoma/donation-items/" + itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(donationItemUpdateBody(UUID.randomUUID(), "Mehl", "Bio", "8", "0.5", "kg", itemUpdatedAt)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        var submissionId = UUID.randomUUID();
        mvc.perform(post("/api/v1/public/jublawoma/donation-commitments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(commitmentBody(submissionId, donationId, itemId, "2")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("committed"));
        mvc.perform(get("/api/v1/public/jublawoma/donations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].remaining").value("6"));

        mvc.perform(get("/api/v1/studio/jublawoma/donation-commitments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("donationId", donationId.toString())
                        .param("search", "anna"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].itemQuantity").value("8"))
                .andExpect(jsonPath("$.content[0].quantity").value("2"));
        mvc.perform(get("/api/v1/studio/jublawoma/donation-commitments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));
        mvc.perform(get("/api/v1/studio/jublawoma/donation-commitments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("donationId", "bad"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        var commitmentId = UUID.fromString((String) jdbc.queryForObject(
                "SELECT id::text FROM jublawoma.donation_commitment WHERE submission_id = ?",
                String.class, submissionId));
        mvc.perform(get("/api/v1/studio/jublawoma/donation-commitments/" + commitmentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.donationTitle").value("Aktion"));
        mvc.perform(get("/api/v1/studio/jublawoma/donation-commitments/" + UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/studio/jublawoma/donation-commitments/" + commitmentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/public/jublawoma/donations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].remaining").value("8"));
        mvc.perform(delete("/api/v1/studio/jublawoma/donation-commitments/" + commitmentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());

        // A commitment survives deleting its item and donation as an orphaned snapshot.
        var secondSubmission = UUID.randomUUID();
        mvc.perform(post("/api/v1/public/jublawoma/donation-commitments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(commitmentBody(secondSubmission, donationId, itemId, "1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("committed"));
        var secondCommitmentId = UUID.fromString((String) jdbc.queryForObject(
                "SELECT id::text FROM jublawoma.donation_commitment WHERE submission_id = ?",
                String.class, secondSubmission));

        mvc.perform(delete("/api/v1/studio/jublawoma/donation-items/" + itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/v1/studio/jublawoma/donations/" + donationId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/public/jublawoma/donations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.donation").doesNotExist())
                .andExpect(jsonPath("$.items").isEmpty());
        mvc.perform(get("/api/v1/studio/jublawoma/donation-commitments/" + secondCommitmentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.donationId").doesNotExist())
                .andExpect(jsonPath("$.donationItemId").doesNotExist())
                .andExpect(jsonPath("$.itemName").value("Mehl"));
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

    private static String donationItemBody(UUID donationId,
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

    private static String donationItemUpdateBody(UUID donationId,
                                                 String name,
                                                 String detail,
                                                 String quantity,
                                                 String step,
                                                 String unit,
                                                 String updatedAt) {
        return "{\"values\":" + donationItemBody(donationId, name, detail, quantity, step, unit)
                + ",\"updatedAt\":\"" + updatedAt + "\"}";
    }

    private static String commitmentBody(UUID submissionId, UUID donationId, UUID itemId, String quantity) {
        return """
                {
                  "submissionId": "%s",
                  "donationId": "%s",
                  "itemId": "%s",
                  "name": "Anna Muster",
                  "phone": "+41 79 123 45 67",
                  "quantity": "%s",
                  "note": "",
                  "website": ""
                }
                """.formatted(submissionId, donationId, itemId, quantity);
    }

    private static String jsonString(Object value) {
        return value == null ? "null" : "\"" + value.toString().replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
