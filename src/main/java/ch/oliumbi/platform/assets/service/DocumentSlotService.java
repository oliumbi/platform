package ch.oliumbi.platform.assets.service;

import ch.oliumbi.platform.assets.api.AssetContent;
import ch.oliumbi.platform.assets.api.DocumentSlotResponse;
import ch.oliumbi.platform.assets.data.DocumentRepository;
import ch.oliumbi.platform.assets.data.DocumentSlotEntity;
import ch.oliumbi.platform.assets.data.DocumentSlotRepository;
import ch.oliumbi.platform.shared.web.ApiException;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DocumentSlotService {
    private static final String SLOT_SITE = "jublawoma";
    private static final Pattern SLOT_KEY = Pattern.compile("[a-z0-9]+(?:-[a-z0-9]+)*");

    private final DocumentSlotRepository slots;
    private final DocumentRepository documents;
    private final DocumentService documentService;

    public DocumentSlotService(
            DocumentSlotRepository slots, DocumentRepository documents, DocumentService documentService) {
        this.slots = slots;
        this.documents = documents;
        this.documentService = documentService;
    }

    @Transactional(readOnly = true)
    public List<DocumentSlotResponse> list(String site) {
        requireSlotSite(site);
        return slots.findAllByOrderByKeyAsc().stream()
                .map(DocumentSlotResponse::fromSlot)
                .toList();
    }

    @Transactional
    public DocumentSlotResponse assign(String site, String key, UUID documentId) {
        requireSlotSite(site);
        requireValidKey(key);
        var document = documents
                .findByIdAndSite(documentId, site)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "resource.not_found", "Document not found"));
        if (!document.isPublicVisible()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "asset.document_not_public",
                    "Only public documents can be linked to a website slot");
        }
        var slot = slots.findById(key).orElseGet(() -> new DocumentSlotEntity(key, documentId));
        slot.setDocumentId(documentId);
        return DocumentSlotResponse.fromSlot(slots.saveAndFlush(slot));
    }

    @Transactional
    public DocumentSlotResponse clear(String site, String key) {
        requireSlotSite(site);
        requireValidKey(key);
        var slot = slots.findById(key)
                .orElseThrow(
                        () -> new ApiException(HttpStatus.NOT_FOUND, "resource.not_found", "Document slot not found"));
        slot.setDocumentId(null);
        return DocumentSlotResponse.fromSlot(slots.saveAndFlush(slot));
    }

    @Transactional(readOnly = true)
    public AssetContent publicContent(String slotKey) {
        requireValidKey(slotKey);
        var slot = slots.findById(slotKey)
                .filter(value -> value.getDocumentId() != null)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "resource.not_found", "Document not found"));
        return documentService.publicContent(slot.getDocumentId());
    }

    private static void requireSlotSite(String site) {
        if (!SLOT_SITE.equals(site)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "resource.not_found", "Document slot not found");
        }
    }

    private static void requireValidKey(String key) {
        if (key == null || !SLOT_KEY.matcher(key).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", "Invalid document slot key");
        }
    }
}
