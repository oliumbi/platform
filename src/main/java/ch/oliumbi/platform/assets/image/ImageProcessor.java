package ch.oliumbi.platform.assets.image;

import ch.oliumbi.platform.shared.web.ApiException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Semaphore;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class ImageProcessor {
    private final ImageDecoder decoder;
    private final ImageRenditions renditions;
    private final Semaphore permits;

    public ImageProcessor(ImageProperties properties) {
        this.decoder = new ImageDecoder(properties);
        this.renditions = new ImageRenditions(properties.masterMaxSide());
        this.permits = new Semaphore(properties.concurrency());
    }

    public List<ImageRendition> process(Path upload, Path directory) {
        if (!permits.tryAcquire()) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE, "asset.processor_busy", "Image processor is busy. Try again.");
        }
        try {
            var format = ImageInput.inspect(upload);
            var orientation = ImageOrientation.read(upload);
            var decoded = decoder.decode(upload);
            try {
                var pixels = orientation == ImageOrientation.NORMAL ? decoded : orientation.apply(decoded);
                try {
                    var results = renditions.generate(pixels, format, directory);
                    Files.delete(upload);
                    return results;
                } finally {
                    if (pixels != decoded) {
                        pixels.flush();
                    }
                }
            } finally {
                decoded.flush();
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        } finally {
            permits.release();
        }
    }
}
