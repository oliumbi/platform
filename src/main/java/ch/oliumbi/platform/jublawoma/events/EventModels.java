package ch.oliumbi.platform.jublawoma.events;

import ch.oliumbi.platform.jublawoma.admin.JublawomaAdminSupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class EventModels {

    private EventModels() {
    }

    public record EventInput(
            @NotBlank @Size(max = 240) String name,
            @Size(max = 100000) String description,
            @NotBlank @Size(max = 240) String location,
            @Size(max = 64) String imageId,
            @NotBlank @Pattern(regexp = "^\\d{4}-\\d{2}-\\d{2}$") String startsOn,
            @NotBlank @Pattern(regexp = "^\\d{4}-\\d{2}-\\d{2}$") String endsOn) {

        public EventInput {
            name = JublawomaAdminSupport.trim(name);
            description = JublawomaAdminSupport.trim(description);
            location = JublawomaAdminSupport.trim(location);
            imageId = JublawomaAdminSupport.trim(imageId);
            startsOn = JublawomaAdminSupport.trim(startsOn);
            endsOn = JublawomaAdminSupport.trim(endsOn);
        }
    }

    public record EventUpdate(
            @NotNull @Valid EventInput values,
            @NotBlank @Size(max = 64) String updatedAt) {

        public EventUpdate {
            updatedAt = JublawomaAdminSupport.trim(updatedAt);
        }
    }

    public record EventResponse(
            String id,
            String name,
            String description,
            String location,
            String imageId,
            String startsOn,
            String endsOn,
            String createdAt,
            String updatedAt) {
    }
}
