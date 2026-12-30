package ch.oliumbi.platform.zelglihof.reservations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.oliumbi.platform.shared.web.ApiException;
import ch.oliumbi.platform.zelglihof.products.ProductEntity;
import ch.oliumbi.platform.zelglihof.products.ProductVariantEntity;
import ch.oliumbi.platform.zelglihof.products.ProductVariantRepository;
import ch.oliumbi.platform.zelglihof.reservations.ProductReservationStudioModels.ReservationCancelRequest;
import ch.oliumbi.platform.zelglihof.reservations.ProductReservationStudioModels.ReservationStatusInput;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

class ProductReservationStudioServiceTest {

    private ProductReservationRepository reservations;
    private ProductVariantRepository variants;
    private ProductReservationStudioService service;

    @BeforeEach
    void setUp() {
        reservations = mock(ProductReservationRepository.class);
        variants = mock(ProductVariantRepository.class);
        service = new ProductReservationStudioService(reservations, variants);
        when(reservations.saveAndFlush(any(ProductReservationEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void updateStatusGuardsCancellationMissingStaleAndCancelledRows() {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.parse("2026-12-01T10:00:00Z");
        assertApi(
                () -> service.updateStatus(id, new ReservationStatusInput("cancelled"), now.toString()),
                HttpStatus.FORBIDDEN,
                "auth.forbidden");
        verify(reservations, never()).findLockedById(any());

        when(reservations.findLockedById(id)).thenReturn(Optional.empty());
        assertApi(
                () -> service.updateStatus(id, new ReservationStatusInput("completed"), now.toString()),
                HttpStatus.NOT_FOUND,
                "resource.not_found");

        var cancelled = reservation(id, now, "cancelled", 5, null);
        when(reservations.findLockedById(id)).thenReturn(Optional.of(cancelled));
        assertApi(
                () -> service.updateStatus(id, new ReservationStatusInput("completed"), now.toString()),
                HttpStatus.FORBIDDEN,
                "auth.forbidden");

        var active = reservation(id, now, "new", 5, null);
        when(reservations.findLockedById(id)).thenReturn(Optional.of(active));
        assertApi(
                () -> service.updateStatus(
                        id,
                        new ReservationStatusInput("completed"),
                        now.plusSeconds(1).toString()),
                HttpStatus.CONFLICT,
                "resource.conflict");
        assertApi(
                () -> service.updateStatus(id, new ReservationStatusInput("completed"), "bad"),
                HttpStatus.BAD_REQUEST,
                "validation.failed");

        var updated = service.updateStatus(id, new ReservationStatusInput("completed"), now.toString());
        assertThat(updated.status()).isEqualTo("completed");
        assertThat(OffsetDateTime.parse(updated.updatedAt())).isAfter(now);
    }

    @Test
    void cancelRestoresTrackedStockExactlyOnceAndMarksRestoration() {
        var id = UUID.randomUUID();
        var variantId = UUID.randomUUID();
        var now = OffsetDateTime.parse("2026-12-01T10:00:00Z");
        var reservation = reservation(id, now, "new", 2, variantId);
        var variant = variant(variantId, 3);
        when(reservations.findLockedById(id)).thenReturn(Optional.of(reservation));
        when(variants.findLockedById(variantId)).thenReturn(Optional.of(variant));

        var cancelled = service.cancel(id, new ReservationCancelRequest(now.toString(), "Nicht abgeholt"), "manager");
        assertThat(cancelled.status()).isEqualTo("cancelled");
        assertThat(cancelled.stockRestored()).isTrue();
        assertThat(cancelled.cancelledBy()).isEqualTo("manager");
        assertThat(cancelled.cancellationReason()).isEqualTo("Nicht abgeholt");
        assertThat(variant.getQuantity()).isEqualTo(5);
        assertThat(OffsetDateTime.parse(cancelled.updatedAt())).isAfter(now);

        assertApi(
                () -> service.cancel(id, new ReservationCancelRequest(cancelled.updatedAt(), "Again"), "manager"),
                HttpStatus.FORBIDDEN,
                "auth.forbidden");
        assertThat(variant.getQuantity()).isEqualTo(5);
    }

    @Test
    void cancelWithoutTrackedVariantLeavesRestoredFlagFalse() {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.parse("2026-12-01T10:00:00Z");
        var reservation = reservation(id, now, "in-progress", 1, null);
        when(reservations.findLockedById(id)).thenReturn(Optional.of(reservation));

        var cancelled = service.cancel(id, new ReservationCancelRequest(now.toString(), null), "manager");
        assertThat(cancelled.status()).isEqualTo("cancelled");
        assertThat(cancelled.stockRestored()).isFalse();
        assertThat(cancelled.cancellationReason()).isNull();
        verify(variants, never()).findLockedById(any());
    }

    @Test
    void cancelGuardsMissingStaleAndCompletedRows() {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.parse("2026-12-01T10:00:00Z");
        when(reservations.findLockedById(id)).thenReturn(Optional.empty());
        assertApi(
                () -> service.cancel(id, new ReservationCancelRequest(now.toString(), null), "manager"),
                HttpStatus.NOT_FOUND,
                "resource.not_found");

        var reservation = reservation(id, now, "new", 1, null);
        when(reservations.findLockedById(id)).thenReturn(Optional.of(reservation));
        assertApi(
                () -> service.cancel(
                        id, new ReservationCancelRequest(now.plusSeconds(1).toString(), null), "manager"),
                HttpStatus.CONFLICT,
                "resource.conflict");
        assertApi(
                () -> service.cancel(id, new ReservationCancelRequest("bad", null), "manager"),
                HttpStatus.BAD_REQUEST,
                "validation.failed");

        var completed = reservation(id, now, "completed", 1, null);
        when(reservations.findLockedById(id)).thenReturn(Optional.of(completed));
        assertApi(
                () -> service.cancel(id, new ReservationCancelRequest(now.toString(), null), "manager"),
                HttpStatus.FORBIDDEN,
                "auth.forbidden");
    }

    @Test
    void getMapsStoredSnapshotAndCancellationFields() {
        var id = UUID.randomUUID();
        var productId = UUID.randomUUID();
        var variantId = UUID.randomUUID();
        var submissionId = UUID.randomUUID();
        var now = OffsetDateTime.parse("2026-12-01T10:00:00Z");
        var entity = reservation(id, now, "cancelled", 4, variantId);
        ReflectionTestUtils.setField(entity, "productId", productId);
        ReflectionTestUtils.setField(entity, "variantDescription", "Mit Saisongem\u00fcse");
        ReflectionTestUtils.setField(entity, "email", "anna@example.test");
        ReflectionTestUtils.setField(entity, "note", "Abholung am Samstag");
        ReflectionTestUtils.setField(entity, "cancelledAt", now);
        ReflectionTestUtils.setField(entity, "cancelledBy", "manager");
        ReflectionTestUtils.setField(entity, "cancellationReason", "Nicht abgeholt");
        ReflectionTestUtils.setField(entity, "stockRestored", true);
        ReflectionTestUtils.setField(entity, "submissionId", submissionId);
        when(reservations.findById(id)).thenReturn(Optional.of(entity));

        var response = service.get(id);

        assertThat(response.id()).isEqualTo(id.toString());
        assertThat(response.productId()).isEqualTo(productId.toString());
        assertThat(response.productVariantId()).isEqualTo(variantId.toString());
        assertThat(response.productName()).isEqualTo("Hofkiste");
        assertThat(response.variantName()).isEqualTo("Klein");
        assertThat(response.variantDescription()).isEqualTo("Mit Saisongem\u00fcse");
        assertThat(response.variantQuantity()).isEqualTo(5);
        assertThat(response.variantPrice()).isEqualTo("CHF 20.00");
        assertThat(response.name()).isEqualTo("Anna");
        assertThat(response.phone()).isEqualTo("079");
        assertThat(response.email()).isEqualTo("anna@example.test");
        assertThat(response.quantity()).isEqualTo(4);
        assertThat(response.note()).isEqualTo("Abholung am Samstag");
        assertThat(response.status()).isEqualTo("cancelled");
        assertThat(response.cancelledAt()).isEqualTo("2026-12-01T10:00:00Z");
        assertThat(response.cancelledBy()).isEqualTo("manager");
        assertThat(response.cancellationReason()).isEqualTo("Nicht abgeholt");
        assertThat(response.stockRestored()).isTrue();
        assertThat(response.submissionId()).isEqualTo(submissionId.toString());
        assertThat(response.createdAt()).isEqualTo("2026-12-01T10:00:00Z");
        assertThat(response.updatedAt()).isEqualTo("2026-12-01T10:00:00Z");
    }

    @Test
    void deleteIsAlwaysForbiddenAndGetMissingIsNotFound() {
        assertApi(() -> service.delete(UUID.randomUUID()), HttpStatus.FORBIDDEN, "auth.forbidden");
        var id = UUID.randomUUID();
        when(reservations.findById(id)).thenReturn(Optional.empty());
        assertApi(() -> service.get(id), HttpStatus.NOT_FOUND, "resource.not_found");
    }

    private static ProductReservationEntity reservation(
            UUID id, OffsetDateTime updatedAt, String status, int quantity, UUID variantId) {
        var entity = new ProductReservationEntity();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "productVariantId", variantId);
        ReflectionTestUtils.setField(entity, "variantQuantity", variantId == null ? null : 5);
        ReflectionTestUtils.setField(entity, "quantity", quantity);
        ReflectionTestUtils.setField(entity, "status", status);
        ReflectionTestUtils.setField(entity, "createdAt", updatedAt);
        ReflectionTestUtils.setField(entity, "updatedAt", updatedAt);
        ReflectionTestUtils.setField(entity, "productName", "Hofkiste");
        ReflectionTestUtils.setField(entity, "variantName", "Klein");
        ReflectionTestUtils.setField(entity, "variantPrice", "CHF 20.00");
        ReflectionTestUtils.setField(entity, "name", "Anna");
        ReflectionTestUtils.setField(entity, "phone", "079");
        return entity;
    }

    private static ProductVariantEntity variant(UUID id, int quantity) {
        var product = new ProductEntity(
                UUID.randomUUID(),
                "Hofkiste",
                "D",
                "B",
                null,
                true,
                true,
                null,
                null,
                OffsetDateTime.now(),
                OffsetDateTime.now());
        return new ProductVariantEntity(
                id, product, "Klein", null, null, "CHF 20.00", quantity, OffsetDateTime.now(), OffsetDateTime.now());
    }

    private static void assertApi(Runnable action, HttpStatus status, String code) {
        assertThatThrownBy(action::run).isInstanceOf(ApiException.class).satisfies(exception -> {
            var api = (ApiException) exception;
            assertThat(api.status()).isEqualTo(status);
            assertThat(api.code()).isEqualTo(code);
        });
    }
}
