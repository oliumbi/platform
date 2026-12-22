package ch.oliumbi.platform.unclet.inquiries;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.oliumbi.platform.shared.web.ApiException;
import ch.oliumbi.platform.unclet.inquiries.InquiryStudioModels.InquiryInput;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class InquiryStudioServiceTest {

    private static final UUID ID = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final OffsetDateTime CREATED_AT = OffsetDateTime.of(2026, 1, 2, 3, 4, 5, 0, ZoneOffset.UTC);

    private final InquiryRepository inquiries = mock(InquiryRepository.class);
    private final InquiryStudioService service = new InquiryStudioService(inquiries);

    @Test
    void updateChecksExistenceStalenessAndIntegrity() {
        var input = new InquiryInput("in-progress");
        when(inquiries.findForUpdate(ID)).thenReturn(Optional.empty());
        assertApi(() -> service.update(ID, input, CREATED_AT.toString()), "resource.not_found", "Inquiry not found");

        var entity = new InquiryEntity(
                ID, "new", "Guest", "guest@example.test", "+41", null, null, null, null, null, CREATED_AT, CREATED_AT);
        when(inquiries.findForUpdate(ID)).thenReturn(Optional.of(entity));
        assertApi(
                () -> service.update(ID, input, CREATED_AT.plusSeconds(1).toString()),
                "resource.conflict",
                "Record changed since it was loaded");

        doThrow(integrity("23514")).when(inquiries).flush();
        assertApi(
                () -> service.update(ID, input, CREATED_AT.toString()),
                "validation.failed",
                "Request failed validation");
        assertThat(entity.getStatus()).isEqualTo("in-progress");
    }

    @Test
    void getAndDeleteRejectMissingRowsAndTranslateDeleteIntegrity() {
        when(inquiries.findById(ID)).thenReturn(Optional.empty());
        assertApi(() -> service.get(ID), "resource.not_found", "Inquiry not found");
        assertApi(() -> service.delete(ID), "resource.not_found", "Inquiry not found");

        var entity = new InquiryEntity(
                ID, "new", "Guest", "guest@example.test", "+41", null, null, null, null, null, CREATED_AT, CREATED_AT);
        when(inquiries.findById(ID)).thenReturn(Optional.of(entity));
        doThrow(integrity("23503")).when(inquiries).flush();
        assertApi(() -> service.delete(ID), "resource.not_found", "A related record is missing");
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
