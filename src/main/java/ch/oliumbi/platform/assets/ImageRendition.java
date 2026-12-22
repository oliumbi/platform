package ch.oliumbi.platform.assets;

public record ImageRendition(ImageSize size, ImageFormat format, int width, int height, StoredFile file) {
}
