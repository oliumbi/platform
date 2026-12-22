package ch.oliumbi.platform.assets.storage;

/**
 * The SHA-256 checksum supplies the content ETag without reading the file on every request.
 */
public record StoredFile(String key, String contentType, long bytes, String checksum) {
}
