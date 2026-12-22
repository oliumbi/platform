package ch.oliumbi.platform.unclet.reviews;

import ch.oliumbi.platform.identity.api.SessionService;
import ch.oliumbi.platform.unclet.service.UncletIntegrationSupport;
import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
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
class ReviewStudioIntegrationTest {

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        UncletIntegrationSupport.configureDatabase(registry);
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
    void clean() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        UncletIntegrationSupport.clean(jdbc);
    }

    @Test
    void studioEndpointsRequireSessionAndPermission() throws Exception {
        mvc.perform(get("/api/v1/studio/unclet/reviews"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));
        mvc.perform(get("/api/v1/studio/unclet/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer wrong-token"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/studio/unclet/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("outsider", "zelglihof.manage")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        mvc.perform(post("/api/v1/studio/unclet/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewBody(5, "Guest", "Description", true)))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/studio/unclet/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("manager", "unclet.manage")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
        mvc.perform(get("/api/v1/studio/unclet/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("admin", "studio.admin")))
                .andExpect(status().isOk());
    }

    @Test
    void createUpdateModerationConflictAndDelete() throws Exception {
        var token = token("manager", "unclet.manage");
        var created = mvc.perform(post("/api/v1/studio/unclet/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewBody(5, "  Guest One  ", "  Great catering  ", false)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.stars").value(5))
                .andExpect(jsonPath("$.name").value("Guest One"))
                .andExpect(jsonPath("$.description").value("Great catering"))
                .andExpect(jsonPath("$.visible").value(false))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedAt").isNotEmpty())
                .andReturn();
        var id = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.id"));
        var updatedAt = (String) JsonPath.read(created.getResponse().getContentAsString(), "$.updatedAt");

        mvc.perform(get("/api/v1/public/unclet/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty());
        mvc.perform(post("/api/v1/studio/unclet/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewBody(6, "Bad", "Invalid stars", true)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(post("/api/v1/studio/unclet/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewBody(5, " ", "Invalid name", true)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        mvc.perform(put("/api/v1/studio/unclet/reviews/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewUpdateBody(5, "Guest One", "Great catering", true, updatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visible").value(true));
        mvc.perform(get("/api/v1/studio/unclet/reviews/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Guest One"));
        mvc.perform(get("/api/v1/public/unclet/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].name").value("Guest One"));
        mvc.perform(put("/api/v1/studio/unclet/reviews/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewUpdateBody(5, "Stale", "Great catering", true, updatedAt)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        var missing = UUID.randomUUID();
        mvc.perform(put("/api/v1/studio/unclet/reviews/" + missing)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewUpdateBody(5, "Missing", "Great catering", true, updatedAt)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(get("/api/v1/studio/unclet/reviews/" + missing)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());

        mvc.perform(delete("/api/v1/studio/unclet/reviews/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/studio/unclet/reviews/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/studio/unclet/reviews/" + id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());

        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM studio.audit_event
                WHERE site = 'unclet' AND action = 'review.create' AND entity_id = ? AND actor_name = 'manager'
                """, Integer.class, id.toString())).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM studio.audit_event
                WHERE site = 'unclet' AND action = 'review.update' AND entity_id = ?
                  AND summary = 'public' AND actor_name = 'manager'
                """, Integer.class, id.toString())).isEqualTo(1);
    }

    @Test
    void listSearchSortPaginationAndValidation() throws Exception {
        var token = token("manager", "unclet.manage");
        mvc.perform(post("/api/v1/studio/unclet/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewBody(5, "Guest One", "Great catering", false)))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/v1/studio/unclet/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewBody(4, "Public Guest", "Submitted review", true)))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/v1/studio/unclet/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("search", "public"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Public Guest"));
        mvc.perform(get("/api/v1/studio/unclet/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Guest One"))
                .andExpect(jsonPath("$.content[1].name").value("Public Guest"));
        mvc.perform(get("/api/v1/studio/unclet/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("page", "0")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(2));
        mvc.perform(get("/api/v1/studio/unclet/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "bad,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(get("/api/v1/studio/unclet/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("page", "-1"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/studio/unclet/reviews")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("search", "x".repeat(241)))
                .andExpect(status().isBadRequest());
    }

    private String token(String name, String... permissions) {
        return UncletIntegrationSupport.token(jdbc, passwords, sessions, name, permissions);
    }

    private static String reviewBody(int stars, String name, String description, boolean visible) {
        return """
                {"stars":%s,"name":"%s","description":"%s","visible":%s}
                """.formatted(stars, name, description, visible);
    }

    private static String reviewUpdateBody(int stars,
                                           String name,
                                           String description,
                                           boolean visible,
                                           String updatedAt) {
        return "{\"values\":" + reviewBody(stars, name, description, visible)
                + ",\"updatedAt\":\"" + updatedAt + "\"}";
    }
}
