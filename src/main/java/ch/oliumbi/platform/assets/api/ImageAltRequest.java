package ch.oliumbi.platform.assets.api;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ImageAltRequest(@NotNull @Size(max = 300) String alt) {
}
