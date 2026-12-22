package ch.oliumbi.platform.jublawoma.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.oliumbi.platform.jublawoma.events.EventModels.EventInput;
import ch.oliumbi.platform.shared.web.ApiException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EventStudioServiceTest {

    private static final UUID IMAGE_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");

    @Test
    void validateParsesDatesAndOptionalImage() {
        var values = EventStudioService.validate(
                new EventInput("Event", "Details", "Club", IMAGE_ID.toString(), "2026-01-02", "2026-01-03"));
        assertThat(values.name()).isEqualTo("Event");
        assertThat(values.description()).isEqualTo("Details");
        assertThat(values.location()).isEqualTo("Club");
        assertThat(values.imageId()).isEqualTo(IMAGE_ID);
        assertThat(values.startsOn()).isEqualTo(LocalDate.of(2026, 1, 2));
        assertThat(values.endsOn()).isEqualTo(LocalDate.of(2026, 1, 3));

        var withoutImage =
                EventStudioService.validate(new EventInput("Event", null, "Club", null, "2026-01-02", "2026-01-02"));
        assertThat(withoutImage.imageId()).isNull();
        assertThat(withoutImage.startsOn()).isEqualTo(LocalDate.of(2026, 1, 2));
    }

    @Test
    void validateRejectsInvalidDatesRangeAndImageId() {
        assertValidation(
                () -> EventStudioService.validate(
                        new EventInput("Event", null, "Club", null, "not-a-date", "2026-01-02")),
                "Invalid startsOn");
        assertValidation(
                () -> EventStudioService.validate(
                        new EventInput("Event", null, "Club", null, "2026-01-03", "2026-01-02")),
                "End must not be before start");
        assertValidation(
                () -> EventStudioService.validate(
                        new EventInput("Event", null, "Club", "not-a-uuid", "2026-01-02", "2026-01-03")),
                "Invalid imageId");
    }

    @Test
    void toResponseMapsEntityIncludingNullImage() {
        var created = OffsetDateTime.of(2026, 1, 2, 3, 4, 5, 0, ZoneOffset.UTC);
        var updated = created.plusHours(1);
        var entity = new EventEntity(
                UUID.fromString("11111111-1111-4111-8111-111111111111"),
                "Event",
                "Details",
                "Club",
                null,
                LocalDate.of(2026, 1, 2),
                LocalDate.of(2026, 1, 3),
                created,
                updated);

        var response = EventStudioService.toResponse(entity);

        assertThat(response.id()).isEqualTo("11111111-1111-4111-8111-111111111111");
        assertThat(response.name()).isEqualTo("Event");
        assertThat(response.description()).isEqualTo("Details");
        assertThat(response.location()).isEqualTo("Club");
        assertThat(response.imageId()).isNull();
        assertThat(response.startsOn()).isEqualTo("2026-01-02");
        assertThat(response.endsOn()).isEqualTo("2026-01-03");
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
