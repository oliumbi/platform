package ch.oliumbi.platform.assets.api;

import ch.oliumbi.platform.assets.data.DocumentSlotEntity;
import java.time.Instant;
import java.util.UUID;

public record DocumentSlotResponse(String key, UUID documentId, Instant createdAt, Instant updatedAt) {
    public static DocumentSlotResponse fromSlot(DocumentSlotEntity slot) {
        return new DocumentSlotResponse(slot.getKey(), slot.getDocumentId(), slot.getCreatedAt(), slot.getUpdatedAt());
    }
}
