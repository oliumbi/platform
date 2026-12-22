package ch.oliumbi.platform.zelglihof.products;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.shared.web.ApiException;
import ch.oliumbi.platform.zelglihof.products.ProductStudioModels.ProductInput;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class ProductStudioServiceTest {

    private ProductRepository products;
    private AssetsService images;
    private ProductStudioService service;

    @BeforeEach
    void setUp() {
        products = mock(ProductRepository.class);
        images = mock(AssetsService.class);
        service = new ProductStudioService(products, images);
        when(products.saveAndFlush(any(ProductEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void createValidatesWindowImageAndPersistsDefaults() {
        assertValidation(
                () -> service.create(input(
                        "Bad",
                        null,
                        null,
                        null,
                        true,
                        true,
                        OffsetDateTime.now().toString(),
                        OffsetDateTime.now().minusMinutes(1).toString())),
                "Start must precede end");
        assertValidation(
                () -> service.create(input("Bad", null, null, null, true, true, "not-a-time", null)),
                "Invalid startsAt");

        var imageId = UUID.randomUUID();
        doThrow(new ApiException(HttpStatus.NOT_FOUND, "resource.not_found", "Image not found"))
                .when(images)
                .requireImage(imageId, "zelglihof");
        assertThatThrownBy(() -> service.create(input("Bad", null, null, imageId.toString(), true, true, null, null)))
                .isInstanceOf(ApiException.class)
                .extracting(exception -> ((ApiException) exception).status())
                .isEqualTo(HttpStatus.NOT_FOUND);
        verify(products, never()).saveAndFlush(any());

        var created = service.create(input("  Hofkiste  ", "Description", "Body", null, true, true, null, null));
        assertThat(created.id()).isNotNull();
        assertThat(created.name()).isEqualTo("Hofkiste");
        assertThat(created.visible()).isTrue();
        assertThat(created.reservable()).isTrue();
        assertThat(created.createdAt()).isEqualTo(created.updatedAt());
        assertThat(created.archivedAt()).isNull();
    }

    @Test
    void updateReportsNotFoundStaleAndSuccessWithNewToken() {
        var id = UUID.randomUUID();
        when(products.findLockedById(id)).thenReturn(Optional.empty());
        assertApi(
                () -> service.update(
                        id,
                        input("Name", "D", "B", null, true, true, null, null),
                        OffsetDateTime.now().toString()),
                HttpStatus.NOT_FOUND,
                "resource.not_found");

        var previous = OffsetDateTime.parse("2026-12-01T10:00:00Z");
        var entity = existing(id, previous);
        when(products.findLockedById(id)).thenReturn(Optional.of(entity));
        assertApi(
                () -> service.update(
                        id,
                        input("Name", "D", "B", null, true, true, null, null),
                        previous.plusSeconds(1).toString()),
                HttpStatus.CONFLICT,
                "resource.conflict");
        assertApi(
                () -> service.update(id, input("Name", "D", "B", null, true, true, null, null), "bad"),
                HttpStatus.BAD_REQUEST,
                "validation.failed");

        var updated = service.update(id, input("New", "D", "B", null, false, false, null, null), previous.toString());
        assertThat(updated.name()).isEqualTo("New");
        assertThat(updated.visible()).isFalse();
        assertThat(InstantSupport.after(updated.updatedAt(), previous)).isTrue();
        verify(products).saveAndFlush(entity);
    }

    @Test
    void archiveHandlesMissingStaleAlreadyArchivedAndSuccess() {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.parse("2026-12-01T10:00:00Z");
        when(products.findLockedById(id)).thenReturn(Optional.empty());
        assertApi(() -> service.archive(id, now.toString(), "manager"), HttpStatus.NOT_FOUND, "resource.not_found");

        var entity = existing(id, now);
        when(products.findLockedById(id)).thenReturn(Optional.of(entity));
        assertApi(
                () -> service.archive(id, now.plusSeconds(1).toString(), "manager"),
                HttpStatus.CONFLICT,
                "resource.conflict");

        var archived = service.archive(id, now.toString(), "manager");
        assertThat(archived.archivedBy()).isEqualTo("manager");
        assertThat(archived.archivedAt()).isNotNull();
        assertApi(() -> service.archive(id, archived.updatedAt(), "manager"), HttpStatus.FORBIDDEN, "auth.forbidden");
    }

    @Test
    void deleteIsAlwaysForbidden() {
        assertApi(() -> service.delete(UUID.randomUUID()), HttpStatus.FORBIDDEN, "auth.forbidden");
    }

    @Test
    void getMapsMissingToNotFound() {
        var id = UUID.randomUUID();
        when(products.findById(id)).thenReturn(Optional.empty());
        assertApi(() -> service.get(id), HttpStatus.NOT_FOUND, "resource.not_found");
    }

    private static ProductEntity existing(UUID id, OffsetDateTime timestamp) {
        return new ProductEntity(id, "Old", "Description", "Body", null, true, true, null, null, timestamp, timestamp);
    }

    private static ProductInput input(
            String name,
            String description,
            String body,
            String imageId,
            Boolean visible,
            Boolean reservable,
            String startsAt,
            String endsAt) {
        return new ProductInput(name, description, body, imageId, visible, reservable, startsAt, endsAt);
    }

    private static void assertValidation(Runnable action, String message) {
        assertThatThrownBy(action::run).isInstanceOf(ApiException.class).satisfies(exception -> {
            var api = (ApiException) exception;
            assertThat(api.status()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(api.code()).isEqualTo("validation.failed");
            assertThat(api.getMessage()).isEqualTo(message);
        });
    }

    private static void assertApi(Runnable action, HttpStatus status, String code) {
        assertThatThrownBy(action::run).isInstanceOf(ApiException.class).satisfies(exception -> {
            var api = (ApiException) exception;
            assertThat(api.status()).isEqualTo(status);
            assertThat(api.code()).isEqualTo(code);
        });
    }

    private static final class InstantSupport {
        private InstantSupport() {}

        static boolean after(String value, OffsetDateTime previous) {
            return OffsetDateTime.parse(value).isAfter(previous);
        }
    }
}
