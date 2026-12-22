package ch.oliumbi.platform.assets.api;

import java.nio.file.Path;

public record AssetContent(
        Path path,
        String contentType,
        long bytes,
        String checksum,
        String downloadName) {
}
