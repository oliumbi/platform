package ch.oliumbi.platform.jublawoma.donations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.oliumbi.platform.jublawoma.donations.DonationModels.DonationInput;
import ch.oliumbi.platform.shared.web.ApiException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DonationStudioServiceTest {

    private static final String STARTS = "2026-01-02T03:04:05Z";
    private static final String ENDS = "2026-01-02T04:04:05Z";

    @Test
    void validateParsesWindow() {
        var values = DonationStudioService.validate(
                new DonationInput("Aktion", "Description", "contact@example.test", STARTS, ENDS));

        assertThat(values.title()).isEqualTo("Aktion");
        assertThat(values.description()).isEqualTo("Description");
        assertThat(values.contact()).isEqualTo("contact@example.test");
        assertThat(values.startsAt()).isEqualTo(OffsetDateTime.parse(STARTS));
        assertThat(values.endsAt()).isEqualTo(OffsetDateTime.parse(ENDS));
    }

    @Test
    void validateRejectsInvalidTimestampsAndRange() {
        assertValidation(
                () -> DonationStudioService.validate(
                        new DonationInput("Aktion", "Description", "contact@example.test", "not-a-time", ENDS)),
                "Invalid startsAt");
        assertValidation(
                () -> DonationStudioService.validate(
                        new DonationInput("Aktion", "Description", "contact@example.test", STARTS, "not-a-time")),
                "Invalid endsAt");
        assertValidation(
                () -> DonationStudioService.validate(
                        new DonationInput("Aktion", "Description", "contact@example.test", ENDS, STARTS)),
                "Start must precede end");
    }

    @Test
    void toResponseMapsEntity() {
        var created = OffsetDateTime.of(2026, 1, 2, 3, 4, 5, 0, ZoneOffset.UTC);
        var startsAt = created.plusMinutes(1);
        var endsAt = created.plusMinutes(2);
        var updated = created.plusMinutes(3);
        var entity = new DonationEntity(
                UUID.fromString("11111111-1111-4111-8111-111111111111"),
                "Aktion",
                "Description",
                "contact@example.test",
                startsAt,
                endsAt,
                created,
                updated);

        var response = DonationStudioService.toResponse(entity);

        assertThat(response.id()).isEqualTo("11111111-1111-4111-8111-111111111111");
        assertThat(response.title()).isEqualTo("Aktion");
        assertThat(response.description()).isEqualTo("Description");
        assertThat(response.contact()).isEqualTo("contact@example.test");
        assertThat(response.startsAt()).isEqualTo(startsAt.toString());
        assertThat(response.endsAt()).isEqualTo(endsAt.toString());
        assertThat(response.createdAt()).isEqualTo(created.toString());
        assertThat(response.updatedAt()).isEqualTo(updated.toString());
    }

    private static void assertValidation(Runnable run, String message) {
        assertThatThrownBy(run::run).isInstanceOf(ApiException.class).satisfies(error -> {
            var api = (ApiException) error;
            assertThat(api.code()).isEqualTo("validation.failed");
            assertThat(api.getMessage()).isEqualTo(message);
        });
    }
}
