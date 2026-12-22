package ch.oliumbi.platform.jublawoma.api;

import ch.oliumbi.platform.shared.web.ApiExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EventsControllerTest {

    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new EventsController())
            .setControllerAdvice(new ApiExceptionHandler())
            .build();

    @Test
    void eventsReadModelReturnsAnEmptyPageInTheWalkingSkeleton() throws Exception {
        mvc.perform(get("/api/v1/public/jublawoma/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.nextPage").doesNotExist());
    }
}
