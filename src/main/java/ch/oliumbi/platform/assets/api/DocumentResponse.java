package ch.oliumbi.platform.assets.api;

import ch.oliumbi.platform.assets.data.DocumentEntity;
import java.time.Instant;
import java.util.UUID;

public record DocumentResponse(
        UUID id,
        String site,
        boolean visible,
        String slug,
        String filename,
        long bytes,
        String checksum,
        Instant createdAt,
        Instant updatedAt) {
    public static DocumentResponse fromDocument(DocumentEntity document) {
        return new DocumentResponse(
                document.getId(),
                document.getSite(),
                document.isPublicVisible(),
                document.getSlug(),
                document.getFilename(),
                document.getByteCount(),
                document.getChecksum(),
                document.getCreatedAt(),
                document.getUpdatedAt());
    }
}
