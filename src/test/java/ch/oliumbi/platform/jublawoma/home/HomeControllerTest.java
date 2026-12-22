package ch.oliumbi.platform.jublawoma.home;

import ch.oliumbi.platform.shared.web.ApiExceptionHandler;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class HomeControllerTest {

    private final HomeService home = mock(HomeService.class);
    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new HomeController(home))
            .setControllerAdvice(new ApiExceptionHandler())
            .build();

    @Test
    void homeReadModelReturnsNextEventAndPromotions() throws Exception {
        when(home.home()).thenReturn(new HomeResponse(null, List.of()));

        mvc.perform(get("/api/v1/public/jublawoma/home"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nextEvent").doesNotExist())
                .andExpect(jsonPath("$.promotions").isArray())
                .andExpect(jsonPath("$.promotions").isEmpty());
    }
}
