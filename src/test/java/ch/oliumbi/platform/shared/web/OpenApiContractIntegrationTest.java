package ch.oliumbi.platform.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(properties = {"springdoc.api-docs.enabled=true", "messaging.worker.initial-delay-ms=3600000"})
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class OpenApiContractIntegrationTest {

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("PLATFORM_TEST_JDBC_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("PLATFORM_TEST_DATABASE_USER"));
        registry.add("spring.datasource.password", () -> System.getenv("PLATFORM_TEST_DATABASE_PASSWORD"));
    }

    @Autowired
    private WebApplicationContext context;

    @Test
    void checkedInSpecMatchesTheGeneratedOpenApiDocument() throws Exception {
        var generated = MockMvcBuilders.webAppContextSetup(context)
                .build()
                .perform(get("/v3/api-docs").with(request -> {
                    request.setServerName("127.0.0.1");
                    request.setServerPort(8080);
                    return request;
                }))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        var checkedIn = Files.readString(Path.of("openapi/openapi-v1.json"));

        Object generatedJson = JsonPath.parse(generated).json();
        Object checkedInJson = JsonPath.parse(checkedIn).json();
        assertThat(generatedJson).isEqualTo(checkedInJson);
    }
}
