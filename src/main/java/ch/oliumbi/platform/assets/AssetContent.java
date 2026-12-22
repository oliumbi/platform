package ch.oliumbi.platform.assets;

import java.nio.file.Path;

public record AssetContent(
        Path path,
        String contentType,
        long bytes,
        String checksum,
        String downloadName) {
}
