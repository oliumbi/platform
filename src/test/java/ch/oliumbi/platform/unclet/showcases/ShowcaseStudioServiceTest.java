package ch.oliumbi.platform.unclet.showcases;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.shared.web.ApiException;
import ch.oliumbi.platform.unclet.showcases.ShowcaseStudioModels.ShowcaseInput;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ShowcaseStudioServiceTest {

    private static final UUID ID = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final OffsetDateTime CREATED_AT = OffsetDateTime.of(2026, 1, 2, 3, 4, 5, 0, ZoneOffset.UTC);

    private final ShowcaseRepository showcases = mock(ShowcaseRepository.class);
    private final AssetsService images = mock(AssetsService.class);
    private final ShowcaseStudioService service = new ShowcaseStudioService(showcases, images);

    @Test
    void createValidatesPublicationImageAndSavesWithTrimmedValues() {
        var imageId = UUID.randomUUID();
        var input = new ShowcaseInput("my-showcase", "  My Showcase  ", " Zurich ", 12,
                imageId.toString(), true, "2026-01-02", " Body ");
        when(showcases.saveAndFlush(any(ShowcaseEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var created = service.create(input);

        verify(images).requireImage(imageId, "unclet");
        assertThat(created.slug()).isEqualTo("my-showcase");
        assertThat(created.title()).isEqualTo("My Showcase");
        assertThat(created.location()).isEqualTo("Zurich");
        assertThat(created.guestCount()).isEqualTo(12);
        assertThat(created.imageId()).isEqualTo(imageId.toString());
        assertThat(created.published()).isTrue();
        assertThat(created.publishedOn()).isEqualTo("2026-01-02");
        assertThat(created.body()).isEqualTo("Body");
    }

    @Test
    void createRejectsPublishedWithoutDateAndInvalidImageId() {
        var missingDate = new ShowcaseInput("missing-date", "Title", "Zurich", 12, null,
                true, null, null);
        assertApi(() -> service.create(missingDate), "validation.failed", "A publication date is required");

        var invalidImage = new ShowcaseInput("bad-image", "Title", "Zurich", 12, "not-a-uuid",
                false, null, null);
        assertApi(() -> service.create(invalidImage), "validation.failed", "Invalid imageId");
        verify(showcases, never()).saveAndFlush(any());
    }

    @Test
    void updateChecksExistenceAndStalenessBeforeFlushing() {
        var input = new ShowcaseInput("my-showcase", "Updated", "Zurich", 12, null,
                false, null, null);
        when(showcases.findForUpdate(ID)).thenReturn(Optional.empty());
        assertApi(() -> service.update(ID, input, CREATED_AT.toString()),
                "resource.not_found", "Showcase not found");

        var stale = new ShowcaseEntity(ID, "my-showcase", "Original", "Zurich", 12, null,
                false, null, null, CREATED_AT, CREATED_AT);
        when(showcases.findForUpdate(ID)).thenReturn(Optional.of(stale));
        assertApi(() -> service.update(ID, input, CREATED_AT.plusSeconds(1).toString()),
                "resource.conflict", "Record changed since it was loaded");

        var updated = service.update(ID, input, CREATED_AT.toString());
        verify(showcases).flush();
        assertThat(updated.title()).isEqualTo("Updated");
        assertThat(updated.updatedAt()).isNotEqualTo(CREATED_AT.toString());
    }

    @Test
    void getAndDeleteRejectMissingRows() {
        when(showcases.findById(ID)).thenReturn(Optional.empty());
        assertApi(() -> service.get(ID), "resource.not_found", "Showcase not found");
        assertApi(() -> service.delete(ID), "resource.not_found", "Showcase not found");
        verify(showcases, never()).delete(any(ShowcaseEntity.class));
    }

    private static void assertApi(Runnable action, String code, String message) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(ApiException.class, exception -> {
                    assertThat(exception.code()).isEqualTo(code);
                    assertThat(exception.getMessage()).isEqualTo(message);
                });
    }
}
