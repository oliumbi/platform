package ch.oliumbi.platform.messaging.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.oliumbi.platform.identity.api.ActorResponse;
import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import ch.oliumbi.platform.identity.api.SessionService;
import ch.oliumbi.platform.messaging.data.MessageAttemptResponse;
import ch.oliumbi.platform.messaging.data.MessageDetailResponse;
import ch.oliumbi.platform.messaging.data.MessageResponse;
import ch.oliumbi.platform.messaging.data.MessageSummaryResponse;
import ch.oliumbi.platform.messaging.service.MessageService;
import ch.oliumbi.platform.shared.web.ApiException;
import ch.oliumbi.platform.shared.web.ApiExceptionHandler;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class StudioMessageControllerTest {

    private static final String TOKEN = "valid-token";
    private static final String NON_ADMIN_TOKEN = "non-admin-token";
    private static final UUID ID = UUID.fromString("11111111-2222-3333-4444-555555555555");

    private final MessageService messageService = mock(MessageService.class);
    private final SessionService sessions = mock(SessionService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(
                    new StudioMessageController(messageService, new IdentityAuthorization(sessions)))
            .setControllerAdvice(new ApiExceptionHandler())
            .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
            .build();

    @BeforeEach
    void authorization() {
        when(sessions.validate(TOKEN))
                .thenReturn(new ActorResponse(UUID.randomUUID(), "admin", List.of("studio.admin")));
        when(sessions.validate(NON_ADMIN_TOKEN))
                .thenReturn(new ActorResponse(UUID.randomUUID(), "manager", List.of("zelglihof.manage")));
        when(sessions.validate(null)).thenThrow(unauthorized());
        when(sessions.validate("wrong-token")).thenThrow(unauthorized());
    }

    @Test
    void historyWithoutAuthorizationIsUnauthorized() throws Exception {
        mvc.perform(get("/api/v1/studio/messages"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));
    }

    @Test
    void historyWithAWrongTokenIsUnauthorized() throws Exception {
        mvc.perform(get("/api/v1/studio/messages").header("Authorization", "Bearer wrong-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));
    }

    @Test
    void historyWithoutStudioAdminIsForbidden() throws Exception {
        mvc.perform(get("/api/v1/studio/messages").header("Authorization", "Bearer " + NON_ADMIN_TOKEN))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
    }

    @Test
    void detailWithoutAuthorizationIsUnauthorized() throws Exception {
        mvc.perform(get("/api/v1/studio/messages/{id}", ID))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));
    }

    @Test
    void historyWithStudioAdminReturnsThePage() throws Exception {
        when(messageService.history(any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 50), 0));

        mvc.perform(get("/api/v1/studio/messages").header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.page.totalElements").value(0));
    }

    @Test
    void summaryWithStudioAdminReturnsTheCounts() throws Exception {
        when(messageService.summary(ID)).thenReturn(new MessageSummaryResponse(1, 2, 3, 4));

        mvc.perform(get("/api/v1/studio/messages/summary")
                        .param("correlationId", ID.toString())
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pending").value(1))
                .andExpect(jsonPath("$.processing").value(2))
                .andExpect(jsonPath("$.sent").value(3))
                .andExpect(jsonPath("$.failed").value(4));
    }

    @Test
    void summaryRequiresCorrelationId() throws Exception {
        mvc.perform(get("/api/v1/studio/messages/summary").header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
    }

    @Test
    void rejectsMalformedCorrelationId() throws Exception {
        mvc.perform(get("/api/v1/studio/messages/summary")
                        .param("correlationId", "not-a-uuid")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
    }

    @Test
    void detailReturnsMessageAndAttempts() throws Exception {
        var message = new MessageResponse(
                ID,
                UUID.randomUUID(),
                "zelglihof",
                "email",
                "hof@zelglihof.ch",
                "visitor@example.com",
                null,
                "Neue Hofanfrage",
                "sent",
                1,
                null,
                null,
                Instant.parse("2026-10-25T10:00:00Z"),
                Instant.parse("2026-10-25T10:00:05Z"),
                Instant.parse("2026-10-25T10:00:00Z"),
                Instant.parse("2026-10-25T10:00:05Z"),
                "default",
                null);
        var attempt = new MessageAttemptResponse(
                1,
                "sent",
                null,
                Instant.parse("2026-10-25T10:00:00Z"),
                Instant.parse("2026-10-25T10:00:05Z"),
                Instant.parse("2026-10-25T10:00:00Z"),
                Instant.parse("2026-10-25T10:00:05Z"));
        when(messageService.get(ID)).thenReturn(new MessageDetailResponse(message, List.of(attempt)));

        mvc.perform(get("/api/v1/studio/messages/{id}", ID).header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message.id").value(ID.toString()))
                .andExpect(jsonPath("$.message.status").value("sent"))
                .andExpect(jsonPath("$.attempts[0].outcome").value("sent"));
    }

    @Test
    void detailOfAnUnknownMessageIsNotFound() throws Exception {
        when(messageService.get(ID))
                .thenThrow(new ApiException(HttpStatus.NOT_FOUND, "resource.not_found", "Message not found"));

        mvc.perform(get("/api/v1/studio/messages/{id}", ID).header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
    }

    private static ApiException unauthorized() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "auth.unauthorized", "Invalid or expired session");
    }
}
