package ch.oliumbi.platform.studio.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ch.oliumbi.platform.identity.api.ActorResponse;
import ch.oliumbi.platform.studio.api.AuditEventResponse;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

class AuditServiceTest {

    private final AuditEventRepository events = mock(AuditEventRepository.class);
    private final PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
    private final AuditService service = new AuditService(events, transactionManager);

    private static ActorResponse actor(UUID id) {
        return new ActorResponse(id, "admin", List.of("studio.admin"));
    }

    @Test
    void normalizesSitesAndRejectsUnknownScopes() {
        assertThat(AuditService.normalizeSite(null)).isNull();
        assertThat(AuditService.normalizeSite("  ")).isNull();
        assertThat(AuditService.normalizeSite(" studio ")).isEqualTo("studio");
        assertThatThrownBy(() -> AuditService.normalizeSite("unknown"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unknown");
    }

    @Test
    void listWithoutSiteUsesTheDefaultOrderingAndClampsTheLimit() {
        var id = UUID.randomUUID();
        var createdAt = Instant.parse("2026-10-25T10:00:00Z");
        var entity = new AuditEventEntity(
                "studio", UUID.randomUUID(), "admin", "account.create", "account", "target-1", "summary", createdAt);
        setField(entity, "id", id);
        when(events.findAllByOrderByCreatedAtDescIdDesc(PageRequest.of(0, 1))).thenReturn(List.of(entity));

        var result = service.list(null, 0);

        assertThat(result)
                .containsExactly(new AuditEventResponse(
                        id, createdAt, "studio", "admin", "account.create", "account", "target-1", "summary"));
    }

    @Test
    void listWithSiteFiltersAndCapsTheLimitAtTwoHundred() {
        when(events.findBySiteOrderByCreatedAtDescIdDesc("studio", PageRequest.of(0, 200)))
                .thenReturn(List.of());

        assertThat(service.list(" studio ", 500)).isEmpty();
    }

    @Test
    void listTrimsAndKeepsLimitsWithinRange() {
        when(events.findBySiteOrderByCreatedAtDescIdDesc("studio", PageRequest.of(0, 10)))
                .thenReturn(List.of());

        assertThat(service.list("studio", 10)).isEmpty();
    }

    @Test
    void recordSavesAnEntityInsideItsOwnTransaction() {
        when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        var actorId = UUID.randomUUID();

        service.record(actor(actorId), " studio ", "account.create", "account", "target-1", "summary");

        var captor = ArgumentCaptor.forClass(AuditEventEntity.class);
        verify(events).save(captor.capture());
        var saved = captor.getValue();
        assertThat(saved.getSite()).isEqualTo("studio");
        assertThat(saved.getActorId()).isEqualTo(actorId);
        assertThat(saved.getActorName()).isEqualTo("admin");
        assertThat(saved.getAction()).isEqualTo("account.create");
        assertThat(saved.getEntity()).isEqualTo("account");
        assertThat(saved.getEntityId()).isEqualTo("target-1");
        assertThat(saved.getSummary()).isEqualTo("summary");
        assertThat(saved.getCreatedAt()).isNotNull();
        verify(transactionManager).commit(any());
    }

    @Test
    void recordSwallowsInvalidScopesAndPersistenceFailures() {
        assertThatCode(() -> service.record(actor(UUID.randomUUID()), "bogus", "action", "entity", null, null))
                .doesNotThrowAnyException();
        verifyNoInteractions(events);
        verifyNoInteractions(transactionManager);

        when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        when(events.save(any())).thenThrow(new IllegalStateException("database unavailable"));

        assertThatCode(() -> service.record(actor(UUID.randomUUID()), "studio", "action", "entity", null, null))
                .doesNotThrowAnyException();
        verify(transactionManager).rollback(any());
        verify(transactionManager, never()).commit(any());
    }

    @Test
    void recordSwallowsANullActorFailure() {
        when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());

        assertThatCode(() -> service.record(null, "studio", "action", "entity", null, null))
                .doesNotThrowAnyException();
        verifyNoInteractions(events);
        verify(transactionManager).rollback(any());
    }

    private static void setField(Object target, String name, Object value) {
        try {
            var field = target.getClass().getDeclaredField(name);
            field.setAccessible(true);
            field.set(target, value);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
