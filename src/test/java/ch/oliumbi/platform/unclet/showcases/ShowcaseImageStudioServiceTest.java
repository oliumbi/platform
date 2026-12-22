package ch.oliumbi.platform.unclet.showcases;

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
import ch.oliumbi.platform.unclet.showcases.ShowcaseImageStudioModels.ShowcaseImageInput;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class ShowcaseImageStudioServiceTest {

    private static final UUID SHOWCASE_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final UUID IMAGE_ID = UUID.fromString("22222222-2222-4222-8222-222222222222");
    private static final OffsetDateTime CREATED_AT = OffsetDateTime.of(2026, 1, 2, 3, 4, 5, 0, ZoneOffset.UTC);

    private final ShowcaseImageRepository showcaseImages = mock(ShowcaseImageRepository.class);
    private final ShowcaseRepository showcases = mock(ShowcaseRepository.class);
    private final AssetsService images = mock(AssetsService.class);
    private final ShowcaseImageStudioService service =
            new ShowcaseImageStudioService(showcaseImages, showcases, images);

    @Test
    void createTranslatesIntegrityConflictAndRequiresParentAndImage() {
        var input = new ShowcaseImageInput(SHOWCASE_ID.toString(), IMAGE_ID.toString(), "Gallery");
        when(showcases.existsById(SHOWCASE_ID)).thenReturn(true);
        when(showcaseImages.saveAndFlush(any(ShowcaseImageEntity.class))).thenThrow(integrity("23505"));
        assertApi(() -> service.create(input), "resource.conflict", "Record conflicts with an existing record");
        verify(images).requireImage(IMAGE_ID, "unclet");

        when(showcases.existsById(SHOWCASE_ID)).thenReturn(false);
        assertApi(() -> service.create(input), "resource.not_found", "Showcase not found");
    }

    @Test
    void updateValidatesKeysStalenessIntegrityAndMissingRows() {
        var wrongKey =
                new ShowcaseImageInput(SHOWCASE_ID.toString(), UUID.randomUUID().toString(), "Wrong");
        assertApi(
                () -> service.update(SHOWCASE_ID, IMAGE_ID, wrongKey, CREATED_AT.toString()),
                "validation.failed",
                "Key does not match the identity columns of unclet.showcase_image");

        var input = new ShowcaseImageInput(SHOWCASE_ID.toString(), IMAGE_ID.toString(), "Updated");
        var key = new ShowcaseImageId(SHOWCASE_ID, IMAGE_ID);
        when(showcaseImages.findForUpdate(key)).thenReturn(Optional.empty());
        assertApi(
                () -> service.update(SHOWCASE_ID, IMAGE_ID, input, CREATED_AT.toString()),
                "resource.not_found",
                "Showcase image not found");

        var entity = new ShowcaseImageEntity(key, "Original", CREATED_AT, CREATED_AT);
        when(showcaseImages.findForUpdate(key)).thenReturn(Optional.of(entity));
        assertApi(
                () -> service.update(
                        SHOWCASE_ID, IMAGE_ID, input, CREATED_AT.plusSeconds(1).toString()),
                "resource.conflict",
                "Record changed since it was loaded");

        doThrow(integrity("23514")).when(showcaseImages).flush();
        assertApi(
                () -> service.update(SHOWCASE_ID, IMAGE_ID, input, CREATED_AT.toString()),
                "validation.failed",
                "Request failed validation");
        assertThat(entity.getDescription()).isEqualTo("Updated");
    }

    @Test
    void deleteTranslatesIntegrityAndRejectsMissingRows() {
        var key = new ShowcaseImageId(SHOWCASE_ID, IMAGE_ID);
        when(showcaseImages.findById(key)).thenReturn(Optional.empty());
        assertApi(() -> service.delete(SHOWCASE_ID, IMAGE_ID), "resource.not_found", "Showcase image not found");

        var entity = new ShowcaseImageEntity(key, "Original", CREATED_AT, CREATED_AT);
        when(showcaseImages.findById(key)).thenReturn(Optional.of(entity));
        doThrow(integrity("23503")).when(showcaseImages).flush();
        assertApi(() -> service.delete(SHOWCASE_ID, IMAGE_ID), "resource.not_found", "A related record is missing");
        verify(showcaseImages).delete(entity);
        verify(showcaseImages, never()).saveAndFlush(any());
    }

    @Test
    void compositeIdHasValueEquality() {
        var left = new ShowcaseImageId(SHOWCASE_ID, IMAGE_ID);
        var same = new ShowcaseImageId(SHOWCASE_ID, IMAGE_ID);
        var other = new ShowcaseImageId(SHOWCASE_ID, UUID.randomUUID());
        assertThat(left).isEqualTo(same).hasSameHashCodeAs(same);
        assertThat(left).isNotEqualTo(other).isNotEqualTo(null);
        assertThat(left.getShowcaseId()).isEqualTo(SHOWCASE_ID);
        assertThat(left.getImageId()).isEqualTo(IMAGE_ID);
    }

    private static DataIntegrityViolationException integrity(String state) {
        return new DataIntegrityViolationException("integrity", new SQLException("db", state));
    }

    private static void assertApi(Runnable action, String code, String message) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(ApiException.class, exception -> {
            assertThat(exception.code()).isEqualTo(code);
            assertThat(exception.getMessage()).isEqualTo(message);
        });
    }
}
