package ch.oliumbi.platform.assets.storage;

import ch.oliumbi.platform.assets.api.AssetKind;
import ch.oliumbi.platform.assets.data.DocumentRepository;
import ch.oliumbi.platform.assets.data.ImageRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class StorageCleanup {
    private static final Logger log = LoggerFactory.getLogger(StorageCleanup.class);

    private final BlobStorage storage;
    private final ImageRepository images;
    private final DocumentRepository documents;

    public StorageCleanup(BlobStorage storage, ImageRepository images, DocumentRepository documents) {
        this.storage = storage;
        this.images = images;
        this.documents = documents;
    }

    @Scheduled(
            fixedDelayString = "${assets.cleanup-delay-ms:3600000}",
            initialDelayString = "${assets.cleanup-delay-ms:3600000}")
    public void cleanup() {
        try {
            storage.cleanup(AssetKind.IMAGE, images::existsById);
            storage.cleanup(AssetKind.DOCUMENT, documents::existsById);
        } catch (RuntimeException exception) {
            log.warn("Asset cleanup deferred ({})", exception.getClass().getSimpleName());
        }
    }
}
