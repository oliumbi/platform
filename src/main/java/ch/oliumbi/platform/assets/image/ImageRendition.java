package ch.oliumbi.platform.assets.image;

import ch.oliumbi.platform.assets.storage.StoredFile;

public record ImageRendition(ImageSize size, ImageFormat format, int width, int height, StoredFile file) {
}
