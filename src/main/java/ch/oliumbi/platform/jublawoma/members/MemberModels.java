package ch.oliumbi.platform.jublawoma.members;

import ch.oliumbi.platform.jublawoma.admin.JublawomaAdminSupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class MemberModels {

    private MemberModels() {
    }

    public record MemberInput(
            @NotBlank @Size(max = 240) String name,
            @Size(max = 64) String imageId,
            @NotBlank @Size(max = 240) String groupName,
            @NotNull Boolean leadership) {

        public MemberInput {
            name = JublawomaAdminSupport.trim(name);
            imageId = JublawomaAdminSupport.trim(imageId);
            groupName = JublawomaAdminSupport.trim(groupName);
        }
    }

    public record MemberUpdate(
            @NotNull @Valid MemberInput values,
            @NotBlank @Size(max = 64) String updatedAt) {

        public MemberUpdate {
            updatedAt = JublawomaAdminSupport.trim(updatedAt);
        }
    }

    public record MemberResponse(
            String id,
            String name,
            boolean leadership,
            String imageId,
            String groupName,
            String createdAt,
            String updatedAt) {
    }
}
