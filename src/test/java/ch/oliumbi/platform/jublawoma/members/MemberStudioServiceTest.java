package ch.oliumbi.platform.jublawoma.members;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.oliumbi.platform.jublawoma.members.MemberModels.MemberInput;
import ch.oliumbi.platform.shared.web.ApiException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MemberStudioServiceTest {

    private static final UUID IMAGE_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");

    @Test
    void validateParsesImageAndLeadership() {
        var values = MemberStudioService.validate(new MemberInput("Zoe", IMAGE_ID.toString(), "Leadership", true));
        assertThat(values.name()).isEqualTo("Zoe");
        assertThat(values.leadership()).isTrue();
        assertThat(values.imageId()).isEqualTo(IMAGE_ID);
        assertThat(values.groupName()).isEqualTo("Leadership");

        var withoutImage = MemberStudioService.validate(new MemberInput("Anna", null, "Group", null));
        assertThat(withoutImage.leadership()).isFalse();
        assertThat(withoutImage.imageId()).isNull();
    }

    @Test
    void validateRejectsInvalidImageId() {
        assertThatThrownBy(() -> MemberStudioService.validate(new MemberInput("Zoe", "not-a-uuid", "Group", false)))
                .isInstanceOf(ApiException.class)
                .satisfies(
                        error -> assertThat(((ApiException) error).getMessage()).isEqualTo("Invalid imageId"));
    }

    @Test
    void toResponseMapsEntity() {
        var created = OffsetDateTime.of(2026, 1, 2, 3, 4, 5, 0, ZoneOffset.UTC);
        var updated = created.plusHours(1);
        var entity = new MemberEntity(
                UUID.fromString("11111111-1111-4111-8111-111111111111"),
                "Zoe",
                true,
                IMAGE_ID,
                "Leadership",
                created,
                updated);

        var response = MemberStudioService.toResponse(entity);

        assertThat(response.id()).isEqualTo("11111111-1111-4111-8111-111111111111");
        assertThat(response.name()).isEqualTo("Zoe");
        assertThat(response.leadership()).isTrue();
        assertThat(response.imageId()).isEqualTo(IMAGE_ID.toString());
        assertThat(response.groupName()).isEqualTo("Leadership");
        assertThat(response.createdAt()).isEqualTo(created.toString());
        assertThat(response.updatedAt()).isEqualTo(updated.toString());
    }
}
