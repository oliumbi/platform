package ch.oliumbi.platform.assets.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.oliumbi.platform.assets.api.AssetKind;
import ch.oliumbi.platform.assets.config.AssetsProperties;
import ch.oliumbi.platform.shared.web.ApiException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalBlobStorageTest {

    @TempDir
    Path temporary;

    private LocalBlobStorage storage(Clock clock) throws IOException {
        return new LocalBlobStorage(new AssetsProperties(temporary, 1024, 24, 1000), clock);
    }

    @Test
    void stagesUploadsPublishesReadsAndDeletesAssetBytes() throws Exception {
        var storage = storage(Clock.systemUTC());
        var id = UUID.randomUUID();

        try (var upload = storage.stage(id)) {
            var uploaded =
                    storage.upload(upload, new ByteArrayInputStream("hello".getBytes(StandardCharsets.UTF_8)), 10);
            assertThat(uploaded).hasContent("hello");
            Files.writeString(upload.directory().resolve("master.jpg"), "image-bytes");
            storage.publish(upload, AssetKind.IMAGE);
        }

        assertThat(storage.file(AssetKind.IMAGE, id, "master.jpg")).hasContent("image-bytes");
        assertThatThrownBy(() -> storage.file(AssetKind.IMAGE, id, "../master.jpg"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.file(AssetKind.IMAGE, id, "missing.jpg"))
                .isInstanceOf(ApiException.class)
                .hasMessage("Asset bytes are unavailable");

        storage.delete(AssetKind.IMAGE, id);
        assertThatThrownBy(() -> storage.file(AssetKind.IMAGE, id, "master.jpg"))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void rejectsDuplicateActiveUploadsAndInvalidPayloads() throws Exception {
        var storage = storage(Clock.systemUTC());
        var id = UUID.randomUUID();
        try (var upload = storage.stage(id)) {
            assertThatThrownBy(() -> storage.stage(id)).isInstanceOf(IllegalStateException.class);
            assertThatThrownBy(() -> storage.upload(upload, new ByteArrayInputStream(new byte[11]), 10))
                    .isInstanceOf(ApiException.class)
                    .extracting(error -> ((ApiException) error).code())
                    .isEqualTo("asset.upload_too_large");
        }

        var emptyId = UUID.randomUUID();
        try (var upload = storage.stage(emptyId)) {
            assertThatThrownBy(() -> storage.upload(upload, new ByteArrayInputStream(new byte[0]), 10))
                    .isInstanceOf(ApiException.class)
                    .extracting(error -> ((ApiException) error).code())
                    .isEqualTo("asset.empty_file");
        }
    }

    @Test
    void cleanupRemovesOldOrphansButKeepsKnownAndActiveUploads() throws Exception {
        var now = Instant.now();
        var clock = Clock.fixed(now.plus(Duration.ofHours(48)), ZoneOffset.UTC);
        var storage = storage(clock);
        var orphan = publish(storage);
        var known = publish(storage);
        var activeId = UUID.randomUUID();
        Files.createDirectories(temporary.resolve("staging").resolve("not-a-uuid"));

        try (var active = storage.stage(activeId)) {
            storage.cleanup(AssetKind.IMAGE, id -> id.equals(known));

            assertThatThrownBy(() -> storage.file(AssetKind.IMAGE, orphan, "master.jpg"))
                    .isInstanceOf(ApiException.class);
            assertThat(storage.file(AssetKind.IMAGE, known, "master.jpg")).exists();
            assertThat(active.directory()).exists();
        }
    }

    @Test
    void cleanupResumesBoundedRunsAndKeepsFreshDirectories() throws Exception {
        var now = Instant.parse("2026-12-22T12:00:00Z");
        var clock = Clock.fixed(now, ZoneOffset.UTC);
        var storage = storage(clock);
        var fresh = publishedDirectory(UUID.randomUUID());
        Files.createDirectories(fresh);
        Files.setLastModifiedTime(fresh, FileTime.from(now));
        List<UUID> orphans = new ArrayList<>();
        for (int index = 0; index < 205; index++) {
            var id = UUID.randomUUID();
            orphans.add(id);
            var directory = publishedDirectory(id);
            Files.createDirectories(directory);
            Files.setLastModifiedTime(directory, FileTime.from(now.minus(Duration.ofHours(25))));
        }

        storage.cleanup(AssetKind.IMAGE, id -> false);

        var remainingAfterFirst = orphans.stream()
                .filter(id -> Files.exists(publishedDirectory(id)))
                .count();
        assertThat(remainingAfterFirst).isPositive().isLessThan(205);
        assertThat(fresh).exists();

        storage.cleanup(AssetKind.IMAGE, id -> false);

        assertThat(orphans.stream()
                        .filter(id -> Files.exists(publishedDirectory(id)))
                        .count())
                .isZero();
        assertThat(fresh).exists();
    }

    private Path publishedDirectory(UUID id) {
        var name = id.toString();
        return temporary
                .resolve("images")
                .resolve(name.substring(0, 2))
                .resolve(name.substring(2, 4))
                .resolve(name);
    }

    private UUID publish(LocalBlobStorage storage) throws IOException {
        var id = UUID.randomUUID();
        try (var upload = storage.stage(id)) {
            Files.writeString(upload.directory().resolve("master.jpg"), "image-bytes");
            storage.publish(upload, AssetKind.IMAGE);
        }
        return id;
    }
}
