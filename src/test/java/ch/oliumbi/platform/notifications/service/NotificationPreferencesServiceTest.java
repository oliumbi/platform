package ch.oliumbi.platform.notifications.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ch.oliumbi.platform.identity.api.AccountService;
import ch.oliumbi.platform.identity.api.ActorResponse;
import ch.oliumbi.platform.notifications.api.NotificationPreferenceRequest;
import ch.oliumbi.platform.notifications.api.NotificationPreferenceResponse;
import ch.oliumbi.platform.notifications.data.AccountNotificationEntity;
import ch.oliumbi.platform.notifications.data.AccountNotificationId;
import ch.oliumbi.platform.notifications.data.AccountNotificationRepository;
import ch.oliumbi.platform.shared.web.ApiException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

class NotificationPreferencesServiceTest {

    private static final UUID ACTOR_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID OTHER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    private final AccountNotificationRepository preferences = mock(AccountNotificationRepository.class);
    private final AccountService accounts = mock(AccountService.class);
    private final NotificationPreferencesService service = new NotificationPreferencesService(preferences, accounts);

    private static ActorResponse actor(String... permissions) {
        return new ActorResponse(ACTOR_ID, "actor", List.of(permissions));
    }

    @Test
    void defaultsMissingPreferencesToBothChannelsEnabled() {
        when(preferences.findByAccountId(ACTOR_ID)).thenReturn(List.of());

        var response = service.get(actor("jublawoma.manage"), null);

        assertThat(response.settings()).singleElement().satisfies(setting -> {
            assertThat(setting.event()).isEqualTo("jublawoma.donation");
            assertThat(setting.inApp()).isTrue();
            assertThat(setting.email()).isTrue();
        });
    }

    @Test
    void mapsStoredPreferencesPerEvent() {
        var now = OffsetDateTime.now();
        when(preferences.findByAccountId(ACTOR_ID))
                .thenReturn(List.of(new AccountNotificationEntity(ACTOR_ID, "jublawoma.donation", false, true, now)));

        var response = service.get(actor("jublawoma.manage"), null);

        assertThat(response.settings()).singleElement().satisfies(setting -> {
            assertThat(setting.inApp()).isFalse();
            assertThat(setting.email()).isTrue();
        });
    }

    @Test
    void adminSeesEveryEventForThemselvesAndOtherAccounts() {
        when(preferences.findByAccountId(ACTOR_ID)).thenReturn(List.of());
        var own = service.get(actor("studio.admin"), null);
        assertThat(own.settings())
                .extracting(NotificationPreferenceResponse.Setting::event)
                .containsExactly("jublawoma.donation", "unclet.inquiry", "zelglihof.inquiry", "zelglihof.reservation");

        when(accounts.permissionNames(OTHER_ID)).thenReturn(List.of("zelglihof.manage"));
        when(preferences.findByAccountId(OTHER_ID)).thenReturn(List.of());
        var other = service.get(actor("studio.admin"), OTHER_ID);
        assertThat(other.settings())
                .extracting(NotificationPreferenceResponse.Setting::event)
                .containsExactly("zelglihof.inquiry", "zelglihof.reservation");
        verify(accounts).permissionNames(OTHER_ID);
    }

    @Test
    void nonAdminCannotReadAnotherAccountsPreferences() {
        assertThatThrownBy(() -> service.get(actor("jublawoma.manage"), OTHER_ID))
                .isInstanceOfSatisfying(ApiException.class, exception -> {
                    assertThat(exception.status()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(exception.code()).isEqualTo("auth.forbidden");
                });
        verifyNoInteractions(accounts);
        verifyNoInteractions(preferences);
    }

    @Test
    void actorWithoutPermissionsGetsEmptyPreferencesWithoutQueryingTheRepository() {
        var response = service.get(new ActorResponse(ACTOR_ID, "actor", null), null);

        assertThat(response.settings()).isEmpty();
        verifyNoInteractions(preferences);
    }

    @Test
    void rejectsUnknownOrMissingEvents() {
        assertThatThrownBy(() -> service.set(
                        actor("studio.admin"), new NotificationPreferenceRequest(null, "unknown.event", true, true)))
                .isInstanceOfSatisfying(ApiException.class, exception -> {
                    assertThat(exception.status()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(exception.code()).isEqualTo("validation.failed");
                });
        assertThatThrownBy(() ->
                        service.set(actor("studio.admin"), new NotificationPreferenceRequest(null, null, true, true)))
                .isInstanceOf(ApiException.class);
        verifyNoInteractions(preferences);
    }

    @Test
    void rejectsMissingChannelSwitches() {
        assertThatThrownBy(() -> service.set(
                        actor("studio.admin"),
                        new NotificationPreferenceRequest(null, "jublawoma.donation", null, true)))
                .isInstanceOfSatisfying(ApiException.class, exception -> {
                    assertThat(exception.status()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(exception.code()).isEqualTo("validation.failed");
                });
        verifyNoInteractions(preferences);
    }

    @Test
    void rejectsMissingEmailChannelSwitch() {
        assertThatThrownBy(() -> service.set(
                        actor("studio.admin"),
                        new NotificationPreferenceRequest(null, "jublawoma.donation", true, null)))
                .isInstanceOfSatisfying(ApiException.class, exception -> {
                    assertThat(exception.status()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(exception.code()).isEqualTo("validation.failed");
                });
        verifyNoInteractions(preferences);
    }

    @Test
    void rejectsEventsOutsideTheActorsManagedSites() {
        assertThatThrownBy(() -> service.set(
                        actor("jublawoma.manage"),
                        new NotificationPreferenceRequest(null, "zelglihof.inquiry", false, false)))
                .isInstanceOfSatisfying(ApiException.class, exception -> {
                    assertThat(exception.status()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(exception.code()).isEqualTo("auth.forbidden");
                });
        verify(preferences, never()).save(any());
    }

    @Test
    void createsANewPreferenceRowWhenNoneExists() {
        when(preferences.findById(new AccountNotificationId(ACTOR_ID, "jublawoma.donation")))
                .thenReturn(Optional.empty());

        service.set(
                actor("jublawoma.manage"), new NotificationPreferenceRequest(null, "jublawoma.donation", false, true));

        var captor = ArgumentCaptor.forClass(AccountNotificationEntity.class);
        verify(preferences).save(captor.capture());
        var saved = captor.getValue();
        assertThat(saved.getAccountId()).isEqualTo(ACTOR_ID);
        assertThat(saved.getEvent()).isEqualTo("jublawoma.donation");
        assertThat(saved.isInApp()).isFalse();
        assertThat(saved.isEmailEnabled()).isTrue();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
    }

    @Test
    void updatesAnExistingPreferenceRowAndKeepsItsCreationTime() {
        var created = OffsetDateTime.now().minusDays(2);
        var existing = new AccountNotificationEntity(ACTOR_ID, "jublawoma.donation", true, true, created);
        when(preferences.findById(new AccountNotificationId(ACTOR_ID, "jublawoma.donation")))
                .thenReturn(Optional.of(existing));

        service.set(
                actor("jublawoma.manage"), new NotificationPreferenceRequest(null, "jublawoma.donation", false, false));

        verify(preferences).save(existing);
        assertThat(existing.isInApp()).isFalse();
        assertThat(existing.isEmailEnabled()).isFalse();
        assertThat(existing.getCreatedAt()).isEqualTo(created);
        assertThat(existing.getUpdatedAt()).isAfter(created);
    }

    @Test
    void adminCanUpdateAnotherAccountsPreferenceWhenThatAccountManagesTheSite() {
        when(accounts.permissionNames(OTHER_ID)).thenReturn(List.of("jublawoma.manage"));
        when(preferences.findById(new AccountNotificationId(OTHER_ID, "jublawoma.donation")))
                .thenReturn(Optional.empty());

        service.set(
                actor("studio.admin"), new NotificationPreferenceRequest(OTHER_ID, "jublawoma.donation", true, false));

        var captor = ArgumentCaptor.forClass(AccountNotificationEntity.class);
        verify(preferences).save(captor.capture());
        assertThat(captor.getValue().getAccountId()).isEqualTo(OTHER_ID);
        assertThat(captor.getValue().isInApp()).isTrue();
        assertThat(captor.getValue().isEmailEnabled()).isFalse();
    }

    @Test
    void adminCannotSetAPreferenceTheTargetAccountCannotManage() {
        when(accounts.permissionNames(OTHER_ID)).thenReturn(List.of("unclet.manage"));

        assertThatThrownBy(() -> service.set(
                        actor("studio.admin"),
                        new NotificationPreferenceRequest(OTHER_ID, "jublawoma.donation", true, true)))
                .isInstanceOfSatisfying(ApiException.class, exception -> {
                    assertThat(exception.status()).isEqualTo(HttpStatus.FORBIDDEN);
                });
        verify(preferences, never()).save(any());
    }

    @Test
    void nonAdminCannotUpdateAnotherAccountsPreference() {
        assertThatThrownBy(() -> service.set(
                        actor("jublawoma.manage"),
                        new NotificationPreferenceRequest(OTHER_ID, "jublawoma.donation", true, true)))
                .isInstanceOfSatisfying(ApiException.class, exception -> {
                    assertThat(exception.status()).isEqualTo(HttpStatus.FORBIDDEN);
                });
        verifyNoInteractions(accounts);
        verify(preferences, never()).save(any());
    }
}
