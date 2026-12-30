package ch.oliumbi.platform.identity.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.oliumbi.platform.shared.web.ApiException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class IdentityAuthorizationTest {

    private static final String TOKEN = "token";
    private final SessionService sessions = mock(SessionService.class);
    private final IdentityAuthorization authorization = new IdentityAuthorization(sessions);

    @Test
    void requireActorValidatesTheBearerToken() {
        var actor = new ActorResponse(UUID.randomUUID(), "user", List.of("studio.admin"));
        when(sessions.validate(TOKEN)).thenReturn(actor);
        when(sessions.validate(null))
                .thenThrow(
                        new ApiException(HttpStatus.UNAUTHORIZED, "auth.unauthorized", "Invalid or expired session"));

        assertThat(authorization.requireActor("Bearer " + TOKEN)).isSameAs(actor);
        assertThat(authorization.requireActor("bEaReR " + TOKEN)).isSameAs(actor);
        assertThatThrownBy(() -> authorization.requireActor("Basic " + TOKEN))
                .isInstanceOfSatisfying(
                        ApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo("auth.unauthorized"));
        assertThatThrownBy(() -> authorization.requireActor(null))
                .isInstanceOfSatisfying(
                        ApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo("auth.unauthorized"));
    }

    @Test
    void requireAdminRejectsActorsWithoutTheAdminPermission() {
        var actor = new ActorResponse(UUID.randomUUID(), "user", List.of("jublawoma.manage"));
        when(sessions.validate(TOKEN)).thenReturn(actor);

        assertThatThrownBy(() -> authorization.requireAdmin("Bearer " + TOKEN))
                .isInstanceOfSatisfying(ApiException.class, exception -> {
                    assertThat(exception.code()).isEqualTo("auth.forbidden");
                });

        when(sessions.validate(TOKEN)).thenReturn(new ActorResponse(UUID.randomUUID(), "admin", null));
        assertThatThrownBy(() -> authorization.requireAdmin("Bearer " + TOKEN)).isInstanceOf(ApiException.class);
    }

    @Test
    void requireManagerAcceptsAdminOrTheTrimmedSitePermission() {
        var admin = new ActorResponse(UUID.randomUUID(), "admin", List.of("studio.admin"));
        when(sessions.validate(TOKEN)).thenReturn(admin);
        assertThat(authorization.requireManager("Bearer " + TOKEN, "jublawoma")).isSameAs(admin);
        assertThat(authorization.requireManager("Bearer " + TOKEN, null)).isSameAs(admin);

        var manager = new ActorResponse(UUID.randomUUID(), "manager", List.of("jublawoma.manage"));
        when(sessions.validate(TOKEN)).thenReturn(manager);
        assertThat(authorization.requireManager("Bearer " + TOKEN, " jublawoma "))
                .isSameAs(manager);
        assertThatThrownBy(() -> authorization.requireManager("Bearer " + TOKEN, "unclet"))
                .isInstanceOfSatisfying(ApiException.class, exception -> {
                    assertThat(exception.code()).isEqualTo("auth.forbidden");
                });
        assertThatThrownBy(() -> authorization.requireManager("Bearer " + TOKEN, null))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> authorization.requireManager("Bearer " + TOKEN, "  "))
                .isInstanceOf(ApiException.class);
    }
}
