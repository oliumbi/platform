package ch.oliumbi.platform.jublawoma.promotions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.oliumbi.platform.jublawoma.promotions.PromotionModels.PromotionInput;
import ch.oliumbi.platform.shared.web.ApiException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PromotionStudioServiceTest {

    private static final String STARTS = "2026-01-02T03:04:05Z";
    private static final String ENDS = "2026-01-02T04:04:05Z";

    @Test
    void validateParsesLinksRangeAndOptionalImage() {
        var values = PromotionStudioService.validate(
                new PromotionInput("Promotion", "Description", "/relative", null, STARTS, ENDS));
        assertThat(values.title()).isEqualTo("Promotion");
        assertThat(values.link()).isEqualTo("/relative");
        assertThat(values.imageId()).isNull();
        assertThat(values.startsAt()).isEqualTo(OffsetDateTime.parse(STARTS));
        assertThat(values.endsAt()).isEqualTo(OffsetDateTime.parse(ENDS));

        var withImage = PromotionStudioService.validate(new PromotionInput(
                "Promotion",
                "Description",
                "https://example.test",
                "11111111-1111-4111-8111-111111111111",
                STARTS,
                ENDS));
        assertThat(withImage.imageId()).isEqualTo(UUID.fromString("11111111-1111-4111-8111-111111111111"));
    }

    @Test
    void validateRejectsInvalidLinkTimestampRangeAndImageId() {
        assertValidation(
                () -> PromotionStudioService.validate(
                        new PromotionInput("Promotion", "Description", "javascript:alert(1)", null, STARTS, ENDS)),
                "Use a relative path, HTTP(S) URL, or email link");
        assertValidation(
                () -> PromotionStudioService.validate(
                        new PromotionInput("Promotion", "Description", "/ok", null, "not-a-time", ENDS)),
                "Invalid startsAt");
        assertValidation(
                () -> PromotionStudioService.validate(
                        new PromotionInput("Promotion", "Description", "/ok", null, ENDS, STARTS)),
                "Start must precede end");
        assertValidation(
                () -> PromotionStudioService.validate(
                        new PromotionInput("Promotion", "Description", "/ok", "not-a-uuid", STARTS, ENDS)),
                "Invalid imageId");
    }

    @Test
    void toResponseMapsEntity() {
        var created = OffsetDateTime.of(2026, 1, 2, 3, 4, 5, 0, ZoneOffset.UTC);
        var startsAt = created.plusMinutes(1);
        var endsAt = created.plusMinutes(2);
        var updated = created.plusMinutes(3);
        var entity = new PromotionEntity(
                UUID.fromString("11111111-1111-4111-8111-111111111111"),
                "Promotion",
                "Description",
                "/link",
                null,
                startsAt,
                endsAt,
                created,
                updated);

        var response = PromotionStudioService.toResponse(entity);

        assertThat(response.id()).isEqualTo("11111111-1111-4111-8111-111111111111");
        assertThat(response.title()).isEqualTo("Promotion");
        assertThat(response.description()).isEqualTo("Description");
        assertThat(response.link()).isEqualTo("/link");
        assertThat(response.imageId()).isNull();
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
