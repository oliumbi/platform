package ch.oliumbi.platform.jublawoma.events;

import ch.oliumbi.platform.shared.web.ApiExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EventsControllerTest {

    private final EventsService events = mock(EventsService.class);
    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new EventsController(events))
            .setControllerAdvice(new ApiExceptionHandler())
            .build();

    @Test
    void eventsReadModelReturnsTheServicePage() throws Exception {
        org.mockito.Mockito.when(events.page(0)).thenReturn(EventsResponse.empty());

        mvc.perform(get("/api/v1/public/jublawoma/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.nextPage").doesNotExist());
    }
}
