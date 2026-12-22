package ch.oliumbi.platform.assets.storage;

import ch.oliumbi.platform.assets.api.AssetKind;
import ch.oliumbi.platform.assets.config.AssetsProperties;
import ch.oliumbi.platform.shared.web.ApiException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.Duration;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class LocalBlobStorage implements BlobStorage {
    private static final Logger log = LoggerFactory.getLogger(LocalBlobStorage.class);
    private static final int COPY_BUFFER_BYTES = 8192;

    private final StorageFiles files;
    private final OrphanCleanup cleanup;
    private final Set<UUID> active = new HashSet<>();

    public LocalBlobStorage(AssetsProperties properties, Clock clock) throws IOException {
        this.files = new StorageFiles(properties.storageRoot());
        this.cleanup = new OrphanCleanup(files, clock, Duration.ofHours(properties.cleanupGraceHours()), active);
    }

    @Override
    public Upload stage(UUID id) {
        synchronized (active) {
            if (!active.add(id)) {
                throw new IllegalStateException("Upload is already active");
            }
            var directory = files.staging().resolve(id.toString());
            try {
                files.checkPath(directory);
                Files.createDirectory(directory);
                return new StagedUpload(id, directory);
            } catch (IOException exception) {
                active.remove(id);
                throw new UncheckedIOException(exception);
            } catch (RuntimeException exception) {
                active.remove(id);
                throw exception;
            }
        }
    }

    @Override
    public Path upload(Upload upload, InputStream input, long maxBytes) {
        var destination = upload.directory().resolve("upload");
        try (input;
                var output = Files.newOutputStream(destination, StandardOpenOption.CREATE_NEW)) {
            byte[] buffer = new byte[COPY_BUFFER_BYTES];
            long total = 0;
            int count;
            while ((count = input.read(buffer)) != -1) {
                total += count;
                if (total > maxBytes) {
                    throw new ApiException(
                            HttpStatus.CONTENT_TOO_LARGE, "asset.upload_too_large", "Upload exceeds the size limit");
                }
                output.write(buffer, 0, count);
            }
            if (total == 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "asset.empty_file", "File is empty");
            }
            return destination;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    @Override
    public void publish(Upload upload, AssetKind kind) {
        var destination = files.directory(kind, upload.id());
        try {
            files.checkPath(destination);
            Files.createDirectories(Objects.requireNonNull(destination.getParent(), "destination parent is missing"));
            Files.move(upload.directory(), destination, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    @Override
    public Path file(AssetKind kind, UUID id, String key) {
        if (!key.matches("[a-z0-9]+[.](jpg|png|pdf)")) {
            throw new IllegalArgumentException("Invalid stored file key");
        }
        var path = files.directory(kind, id).resolve(key);
        files.checkPath(path);
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE, "asset.storage_unavailable", "Asset bytes are unavailable");
        }
        return path;
    }

    @Override
    public void delete(AssetKind kind, UUID id) {
        files.remove(files.directory(kind, id));
    }

    @Override
    public void cleanup(AssetKind kind, Predicate<UUID> metadataExists) {
        cleanup.cleanup(kind, metadataExists);
    }

    private final class StagedUpload implements Upload {
        private final UUID id;
        private final Path directory;
        private boolean closed;

        private StagedUpload(UUID id, Path directory) {
            this.id = id;
            this.directory = directory;
        }

        @Override
        public UUID id() {
            return id;
        }

        @Override
        public Path directory() {
            return directory;
        }

        @Override
        public void close() {
            synchronized (active) {
                if (closed) {
                    return;
                }
                try {
                    files.remove(directory);
                } catch (RuntimeException exception) {
                    // Cleanup must never mask the primary exception of a failed upload.
                    log.warn("Staging cleanup failed for {}", id, exception);
                } finally {
                    closed = true;
                    active.remove(id);
                }
            }
        }
    }
}
