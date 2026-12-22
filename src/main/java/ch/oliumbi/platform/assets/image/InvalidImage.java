package ch.oliumbi.platform.assets.image;

import ch.oliumbi.platform.shared.web.ApiException;
import org.springframework.http.HttpStatus;

final class InvalidImage extends ApiException {
    InvalidImage(String message) {
        super(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "asset.unsupported_media_type", message);
    }

    InvalidImage(String message, Throwable cause) {
        super(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "asset.unsupported_media_type", message);
        initCause(cause);
    }
}
