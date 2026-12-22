package ch.oliumbi.platform.assets.service;

import ch.oliumbi.platform.assets.api.AssetKind;
import ch.oliumbi.platform.assets.storage.BlobStorage;
import ch.oliumbi.platform.shared.web.ApiException;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class AssetDeletionService {
    private static final Logger log = LoggerFactory.getLogger(AssetDeletionService.class);

    private final BlobStorage storage;
    private final TransactionTemplate transactions;

    AssetDeletionService(BlobStorage storage, TransactionTemplate transactions) {
        this.storage = storage;
        this.transactions = transactions;
    }

    public void delete(AssetKind kind, UUID id, Runnable deleteMetadata) {
        // The metadata step reports "unknown id or wrong site" by throwing 404 before anything is removed.
        try {
            transactions.executeWithoutResult(status -> deleteMetadata.run());
        } catch (DataIntegrityViolationException exception) {
            throw new ApiException(HttpStatus.CONFLICT, "asset.in_use", "Asset is still in use");
        }

        try {
            storage.delete(kind, id);
        } catch (RuntimeException exception) {
            log.warn(
                    "{} {} file deletion deferred to cleanup ({})",
                    kind,
                    id,
                    exception.getClass().getSimpleName());
        }
    }
}
