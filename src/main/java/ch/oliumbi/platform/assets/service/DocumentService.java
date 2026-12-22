package ch.oliumbi.platform.assets.service;

import ch.oliumbi.platform.assets.api.AssetContent;
import ch.oliumbi.platform.assets.api.AssetKind;
import ch.oliumbi.platform.assets.api.DocumentCreateRequest;
import ch.oliumbi.platform.assets.api.DocumentResponse;
import ch.oliumbi.platform.assets.api.VisibilityRequest;
import ch.oliumbi.platform.assets.config.AssetsProperties;
import ch.oliumbi.platform.assets.data.DocumentEntity;
import ch.oliumbi.platform.assets.data.DocumentRepository;
import ch.oliumbi.platform.assets.storage.BlobStorage;
import ch.oliumbi.platform.shared.web.ApiException;
import java.io.IOException;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

@Service
public class DocumentService {
    private final DocumentRepository documents;
    private final BlobStorage storage;
    private final AssetsProperties properties;
    private final TransactionTemplate transactions;
    private final AssetDeletionService deletion;

    public DocumentService(
            DocumentRepository documents,
            BlobStorage storage,
            AssetsProperties properties,
            TransactionTemplate transactions,
            AssetDeletionService deletion) {
        this.documents = documents;
        this.storage = storage;
        this.properties = properties;
        this.transactions = transactions;
        this.deletion = deletion;
    }

    public DocumentResponse create(String site, DocumentCreateRequest request, MultipartFile file) throws IOException {
        // The multipart size is known before the copy; the streaming cap in storage stays as defense in depth.
        if (file.getSize() > properties.documentMaxBytes()) {
            throw new ApiException(
                    HttpStatus.CONTENT_TOO_LARGE, "asset.upload_too_large", "Upload exceeds the size limit");
        }
        var id = UUID.randomUUID();
        try (var upload = storage.stage(id)) {
            var input = storage.upload(upload, file.getInputStream(), properties.documentMaxBytes());
            var stored = DocumentProcessor.process(input);
            var document =
                    new DocumentEntity(id, site, request.visible(), request.slug(), stored.bytes(), stored.checksum());
            storage.publish(upload, AssetKind.DOCUMENT);
            // Keep published files until cleanup can reconcile the database if commit fails.
            return transactions.execute(status -> DocumentResponse.fromDocument(documents.saveAndFlush(document)));
        }
    }

    @Transactional(readOnly = true)
    public Page<DocumentResponse> list(String site, Boolean visible, Pageable pageable) {
        var page = visible == null
                ? documents.findBySite(site, pageable)
                : documents.findBySiteAndPublicVisible(site, visible, pageable);
        return page.map(DocumentResponse::fromDocument);
    }

    @Transactional(readOnly = true)
    public DocumentResponse get(UUID id, String site) {
        return DocumentResponse.fromDocument(documents
                .findByIdAndSite(id, site)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "resource.not_found", "Document not found")));
    }

    @Transactional(readOnly = true)
    public AssetContent content(UUID id, String site) {
        return content(documents
                .findByIdAndSite(id, site)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "resource.not_found", "Document not found")));
    }

    // Public document reads resolve only visible rows; hidden or unknown ids are 404.
    @Transactional(readOnly = true)
    public AssetContent publicContent(UUID id) {
        return content(documents
                .findByIdAndPublicVisibleTrue(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "resource.not_found", "Document not found")));
    }

    private AssetContent content(DocumentEntity document) {
        var path = storage.file(AssetKind.DOCUMENT, document.getId(), DocumentProcessor.FILE_KEY);
        return new AssetContent(
                path,
                DocumentProcessor.CONTENT_TYPE,
                document.getByteCount(),
                document.getChecksum(),
                document.getFilename());
    }

    @Transactional
    public DocumentResponse visibility(UUID id, String site, VisibilityRequest request) {
        var document = documents
                .findLockedByIdAndSite(id, site)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "resource.not_found", "Document not found"));
        document.setPublicVisible(request.visible());
        documents.flush();
        return DocumentResponse.fromDocument(document);
    }

    public void delete(UUID id, String site) {
        deletion.delete(AssetKind.DOCUMENT, id, () -> {
            // An unknown id and a row owned by another site both surface as 404, consistent with get().
            var asset = documents
                    .findLockedByIdAndSite(id, site)
                    .orElseThrow(
                            () -> new ApiException(HttpStatus.NOT_FOUND, "resource.not_found", "Document not found"));
            documents.delete(asset);
        });
    }
}
