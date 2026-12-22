package ch.oliumbi.platform.assets;

import jakarta.validation.constraints.NotNull;

public record VisibilityRequest(@NotNull Boolean visible) {
}
