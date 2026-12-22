package ch.oliumbi.platform.jublawoma.api;

import ch.oliumbi.platform.jublawoma.events.EventsController;
import ch.oliumbi.platform.jublawoma.events.EventsResponse;
import ch.oliumbi.platform.jublawoma.events.EventsService;
import ch.oliumbi.platform.jublawoma.home.HomeResponse;
import ch.oliumbi.platform.jublawoma.home.HomeService;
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
    private final HomeService home = mock(HomeService.class);
    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new EventsController(events, home))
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

    @Test
    void homeReadModelReturnsNextEventAndPromotions() throws Exception {
        org.mockito.Mockito.when(home.home()).thenReturn(new HomeResponse(null, java.util.List.of()));

        mvc.perform(get("/api/v1/public/jublawoma/home"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nextEvent").doesNotExist())
                .andExpect(jsonPath("$.promotions").isArray())
                .andExpect(jsonPath("$.promotions").isEmpty());
    }
}
