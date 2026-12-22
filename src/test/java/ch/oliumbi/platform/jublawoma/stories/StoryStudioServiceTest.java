package ch.oliumbi.platform.jublawoma.stories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.oliumbi.platform.jublawoma.stories.StoryModels.StoryInput;
import ch.oliumbi.platform.shared.web.ApiException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StoryStudioServiceTest {

    private static final UUID IMAGE_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");

    @Test
    void validateParsesPublicationAndOptionalImage() {
        var published = StoryStudioService.validate(new StoryInput(
                "my-story", "Title", "Description", "Author", IMAGE_ID.toString(), "Body", true, "2026-01-02"));
        assertThat(published.slug()).isEqualTo("my-story");
        assertThat(published.imageId()).isEqualTo(IMAGE_ID);
        assertThat(published.published()).isTrue();
        assertThat(published.publishedOn()).isEqualTo(LocalDate.of(2026, 1, 2));

        var draft = StoryStudioService.validate(
                new StoryInput("my-story", "Title", "Description", "Author", null, "Body", false, null));
        assertThat(draft.published()).isFalse();
        assertThat(draft.publishedOn()).isNull();
        assertThat(draft.imageId()).isNull();
    }

    @Test
    void validateRejectsMissingPublicationDateInvalidDateAndImageId() {
        assertValidation(
                () -> StoryStudioService.validate(
                        new StoryInput("my-story", "Title", "Description", "Author", null, "Body", true, null)),
                "A publication date is required");
        assertValidation(
                () -> StoryStudioService.validate(new StoryInput(
                        "my-story", "Title", "Description", "Author", null, "Body", false, "not-a-date")),
                "Invalid publishedOn");
        assertValidation(
                () -> StoryStudioService.validate(new StoryInput(
                        "my-story", "Title", "Description", "Author", "not-a-uuid", "Body", false, null)),
                "Invalid imageId");
    }

    @Test
    void toResponseMapsEntity() {
        var created = OffsetDateTime.of(2026, 1, 2, 3, 4, 5, 0, ZoneOffset.UTC);
        var updated = created.plusHours(1);
        var entity = new StoryEntity(
                UUID.fromString("11111111-1111-4111-8111-111111111111"),
                "my-story",
                "Title",
                "Description",
                "Author",
                null,
                "Body",
                true,
                LocalDate.of(2026, 1, 2),
                created,
                updated);

        var response = StoryStudioService.toResponse(entity);

        assertThat(response.id()).isEqualTo("11111111-1111-4111-8111-111111111111");
        assertThat(response.slug()).isEqualTo("my-story");
        assertThat(response.title()).isEqualTo("Title");
        assertThat(response.description()).isEqualTo("Description");
        assertThat(response.author()).isEqualTo("Author");
        assertThat(response.imageId()).isNull();
        assertThat(response.body()).isEqualTo("Body");
        assertThat(response.published()).isTrue();
        assertThat(response.publishedOn()).isEqualTo("2026-01-02");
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
