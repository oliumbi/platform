package ch.oliumbi.platform.unclet.reviews;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.oliumbi.platform.shared.web.ApiException;
import ch.oliumbi.platform.unclet.reviews.ReviewStudioModels.ReviewInput;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class ReviewStudioServiceTest {

    private static final UUID ID = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final OffsetDateTime CREATED_AT = OffsetDateTime.of(2026, 1, 2, 3, 4, 5, 0, ZoneOffset.UTC);

    private final ReviewRepository reviews = mock(ReviewRepository.class);
    private final ReviewStudioService service = new ReviewStudioService(reviews);

    @Test
    void createTranslatesIntegrityConflicts() {
        when(reviews.saveAndFlush(any(ReviewEntity.class))).thenThrow(integrity("23505"));
        var input = new ReviewInput(5, "Guest", "Great", true);
        assertApi(() -> service.create(input), "resource.conflict", "Record conflicts with an existing record");
    }

    @Test
    void updateChecksExistenceStalenessAndIntegrity() {
        var input = new ReviewInput(5, "Guest", "Great", true);
        when(reviews.findForUpdate(ID)).thenReturn(Optional.empty());
        assertApi(() -> service.update(ID, input, CREATED_AT.toString()), "resource.not_found", "Review not found");

        var entity = new ReviewEntity(ID, 4, "Guest", "Good", false, null, CREATED_AT, CREATED_AT);
        when(reviews.findForUpdate(ID)).thenReturn(Optional.of(entity));
        assertApi(
                () -> service.update(ID, input, CREATED_AT.plusSeconds(1).toString()),
                "resource.conflict",
                "Record changed since it was loaded");

        doThrow(integrity("23514")).when(reviews).flush();
        assertApi(
                () -> service.update(ID, input, CREATED_AT.toString()),
                "validation.failed",
                "Request failed validation");
        assertThat(entity.isVisible()).isTrue();
        assertThat(entity.getName()).isEqualTo("Guest");
    }

    @Test
    void getAndDeleteRejectMissingRowsAndTranslateDeleteIntegrity() {
        when(reviews.findById(ID)).thenReturn(Optional.empty());
        assertApi(() -> service.get(ID), "resource.not_found", "Review not found");
        assertApi(() -> service.delete(ID), "resource.not_found", "Review not found");

        var entity = new ReviewEntity(ID, 5, "Guest", "Great", true, null, CREATED_AT, CREATED_AT);
        when(reviews.findById(ID)).thenReturn(Optional.of(entity));
        doThrow(integrity("23503")).when(reviews).flush();
        assertApi(() -> service.delete(ID), "resource.not_found", "A related record is missing");
        verify(reviews).delete(entity);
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
