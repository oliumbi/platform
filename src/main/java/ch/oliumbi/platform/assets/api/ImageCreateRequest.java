package ch.oliumbi.platform.assets.api;

import jakarta.validation.constraints.Size;

public record ImageCreateRequest(
        Boolean visible, @Size(max = 300) String alt) {
    public ImageCreateRequest {
        visible = Boolean.TRUE.equals(visible);
        alt = alt == null ? "" : alt.trim();
    }

    public ImageCreateRequest(Boolean visible) {
        this(visible, "");
    }
}
