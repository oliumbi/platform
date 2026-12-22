package ch.oliumbi.platform.jublawoma.members;

import ch.oliumbi.platform.jublawoma.home.StudioIntegrationSupport;
import ch.oliumbi.platform.identity.api.SessionService;
import com.jayway.jsonpath.JsonPath;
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
class MemberStudioIntegrationTest {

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
    void memberCrudAffectsPublicRead() throws Exception {
        var token = token("manager", "jublawoma.manage");
        var imageId = StudioIntegrationSupport.insertImage(jdbc, "jublawoma", true, "Member alt");

        var memberCreated = mvc.perform(post("/api/v1/studio/jublawoma/members")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(memberBody("Zoe", imageId, "Leadership", true)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.leadership").value(true))
                .andReturn();
        var memberId = UUID.fromString(JsonPath.read(memberCreated.getResponse().getContentAsString(), "$.id"));
        var memberUpdatedAt = (String) JsonPath.read(memberCreated.getResponse().getContentAsString(), "$.updatedAt");
        mvc.perform(post("/api/v1/studio/jublawoma/members")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(memberBody("Anna", null, "Group", false)))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/v1/public/jublawoma/members"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].name").value("Anna"))
                .andExpect(jsonPath("$.items[1].name").value("Zoe"));
        mvc.perform(put("/api/v1/studio/jublawoma/members/" + memberId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(memberUpdateBody("Zoe Updated", imageId, "Group", false, memberUpdatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Zoe Updated"));
        mvc.perform(get("/api/v1/studio/jublawoma/members")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Anna"))
                .andExpect(jsonPath("$.content[1].name").value("Zoe Updated"));

        mvc.perform(delete("/api/v1/studio/jublawoma/members/" + memberId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/studio/jublawoma/members/" + memberId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    private String token(String name, String... permissions) {
        return StudioIntegrationSupport.token(jdbc, passwords, sessions, name, permissions);
    }

    private static String memberBody(String name, UUID imageId, String groupName, boolean leadership) {
        return """
                {"name":"%s","imageId":%s,"groupName":"%s","leadership":%s}
                """.formatted(name, jsonString(imageId), groupName, leadership);
    }

    private static String memberUpdateBody(String name,
                                           UUID imageId,
                                           String groupName,
                                           boolean leadership,
                                           String updatedAt) {
        return "{\"values\":" + memberBody(name, imageId, groupName, leadership)
                + ",\"updatedAt\":\"" + updatedAt + "\"}";
    }

    private static String jsonString(Object value) {
        return value == null ? "null" : "\"" + value.toString().replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
