package ch.oliumbi.platform.unclet.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.oliumbi.platform.shared.web.ApiException;
import ch.oliumbi.platform.unclet.inquiries.InquirySubmissionRequest;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UncletSubmissionServiceTest {

    @Test
    void validateDateRejectsPastAndMalformedDatesButAllowsTodayAndFuture() {
        var today = LocalDate.of(2026, 12, 22);
        assertThat(UncletSubmissionService.validateDate(null, today)).isNull();
        assertThat(UncletSubmissionService.validateDate("  ", today)).isNull();
        assertThat(UncletSubmissionService.validateDate("2026-12-22", today)).isEqualTo(today);
        assertThat(UncletSubmissionService.validateDate("2026-12-23", today)).isEqualTo(today.plusDays(1));

        assertThatThrownBy(() -> UncletSubmissionService.validateDate("2026-12-21", today))
                .isInstanceOfSatisfying(ApiException.class, exception -> {
                    assertThat(exception.code()).isEqualTo("validation.failed");
                    assertThat(exception.getMessage()).isEqualTo("Date must not be in the past");
                });
        assertThatThrownBy(() -> UncletSubmissionService.validateDate("2026-13-40", today))
                .isInstanceOfSatisfying(ApiException.class, exception -> {
                    assertThat(exception.code()).isEqualTo("validation.failed");
                    assertThat(exception.getMessage()).isEqualTo("Invalid date");
                });
    }

    @Test
    void honeypotAndInquiryValuesTrimAndNormalizeOptionalFields() {
        assertThat(UncletSubmissionService.isHoneypot(null)).isFalse();
        assertThat(UncletSubmissionService.isHoneypot("")).isFalse();
        assertThat(UncletSubmissionService.isHoneypot("   ")).isTrue();
        assertThat(UncletSubmissionService.isHoneypot("spam")).isTrue();

        var request = new InquirySubmissionRequest(
                UUID.randomUUID(),
                "  Alice  ",
                " alice@example.test ",
                " +41 79 ",
                "2026-12-31",
                "  Hall  ",
                12,
                "  note  ",
                null);
        Map<String, Object> values = UncletSubmissionService.inquiryValues(request, "ABC123");
        assertThat(values)
                .containsEntry("name", "Alice")
                .containsEntry("email", "alice@example.test")
                .containsEntry("phone", "+41 79")
                .containsEntry("date", "2026-12-31")
                .containsEntry("location", "Hall")
                .containsEntry("guests", 12)
                .containsEntry("note", "note")
                .containsEntry("reference", "ABC123");

        var empty =
                new InquirySubmissionRequest(UUID.randomUUID(), "Bob", "bob@example.test", "+41", "", " ", 1, "", null);
        assertThat(UncletSubmissionService.inquiryValues(empty, "REF"))
                .containsEntry("date", "")
                .containsEntry("location", "")
                .containsEntry("note", "");
    }

    @Test
    void referenceForProducesStableUppercaseDigestPrefix() {
        var id = UUID.fromString("11111111-2222-3333-4444-555555555555");
        var reference = UncletSubmissionService.referenceFor(id);

        assertThat(reference).hasSize(12).matches("[0-9A-F]{12}");
        assertThat(reference).isEqualTo(UncletSubmissionService.referenceFor(id));
        assertThat(reference).isNotEqualTo(UncletSubmissionService.referenceFor(UUID.randomUUID()));
    }
}
