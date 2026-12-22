package ch.oliumbi.platform.jublawoma.stories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.oliumbi.platform.jublawoma.stories.StoryImageModels.StoryImageInput;
import ch.oliumbi.platform.shared.web.ApiException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StoryImageStudioServiceTest {

    private static final UUID STORY_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final UUID IMAGE_ID = UUID.fromString("22222222-2222-4222-8222-222222222222");

    @Test
    void parseKeyParsesBothUuids() {
        var key = StoryImageStudioService.parseKey(
                new StoryImageInput(STORY_ID.toString(), IMAGE_ID.toString(), "Description"));

        assertThat(key.getStoryId()).isEqualTo(STORY_ID);
        assertThat(key.getImageId()).isEqualTo(IMAGE_ID);
        assertThat(new StoryImageId(STORY_ID, IMAGE_ID)).isEqualTo(key);
        assertThat(new StoryImageId(STORY_ID, IMAGE_ID).hashCode()).isEqualTo(key.hashCode());
    }

    @Test
    void parseKeyRejectsInvalidIds() {
        assertValidation(
                () -> StoryImageStudioService.parseKey(
                        new StoryImageInput("not-a-uuid", IMAGE_ID.toString(), "Description")),
                "Invalid storyId");
        assertValidation(
                () -> StoryImageStudioService.parseKey(
                        new StoryImageInput(STORY_ID.toString(), "not-a-uuid", "Description")),
                "Invalid imageId");
    }

    @Test
    void toResponseMapsEntity() {
        var created = OffsetDateTime.of(2026, 1, 2, 3, 4, 5, 0, ZoneOffset.UTC);
        var updated = created.plusHours(1);
        var entity = new StoryImageEntity(new StoryImageId(STORY_ID, IMAGE_ID), "Description", created, updated);

        var response = StoryImageStudioService.toResponse(entity);

        assertThat(response.storyId()).isEqualTo(STORY_ID.toString());
        assertThat(response.imageId()).isEqualTo(IMAGE_ID.toString());
        assertThat(response.description()).isEqualTo("Description");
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
