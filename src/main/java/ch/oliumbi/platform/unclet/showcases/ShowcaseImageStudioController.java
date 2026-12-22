package ch.oliumbi.platform.unclet.showcases;

import ch.oliumbi.platform.identity.api.AuditRecorder;
import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import ch.oliumbi.platform.unclet.showcases.ShowcaseImageStudioModels.ShowcaseImageInput;
import ch.oliumbi.platform.unclet.showcases.ShowcaseImageStudioModels.ShowcaseImageResponse;
import ch.oliumbi.platform.unclet.showcases.ShowcaseImageStudioModels.ShowcaseImageUpdate;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController("uncletShowcaseImageStudioController")
@RequestMapping("/api/v1/studio/unclet/showcase-images")
public class ShowcaseImageStudioController {

    private static final String SITE = "unclet";

    private final ShowcaseImageStudioService showcaseImages;
    private final IdentityAuthorization identity;
    private final AuditRecorder audits;

    public ShowcaseImageStudioController(ShowcaseImageStudioService showcaseImages,
                                         IdentityAuthorization identity,
                                         AuditRecorder audits) {
        this.showcaseImages = showcaseImages;
        this.identity = identity;
        this.audits = audits;
    }

    @GetMapping
    public PagedModel<ShowcaseImageResponse> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String showcaseId,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        identity.requireManager(authorization, SITE);
        return showcaseImages.list(showcaseId, page, size, search, sort);
    }

    @GetMapping("/{showcaseId}/{imageId}")
    public ShowcaseImageResponse get(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID showcaseId,
            @PathVariable UUID imageId) {
        identity.requireManager(authorization, SITE);
        return showcaseImages.get(showcaseId, imageId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ShowcaseImageResponse create(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody ShowcaseImageInput body) {
        var actor = identity.requireManager(authorization, SITE);
        var created = showcaseImages.create(body);
        audits.record(actor, SITE, "showcase-image.create", "showcase-image",
                composite(created.showcaseId(), created.imageId()), null);
        return created;
    }

    @PutMapping("/{showcaseId}/{imageId}")
    public ShowcaseImageResponse update(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID showcaseId,
            @PathVariable UUID imageId,
            @Valid @RequestBody ShowcaseImageUpdate body) {
        var actor = identity.requireManager(authorization, SITE);
        var updated = showcaseImages.update(showcaseId, imageId, body.values(), body.updatedAt());
        audits.record(actor, SITE, "showcase-image.update", "showcase-image",
                composite(showcaseId, imageId), null);
        return updated;
    }

    @DeleteMapping("/{showcaseId}/{imageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID showcaseId,
            @PathVariable UUID imageId) {
        var actor = identity.requireManager(authorization, SITE);
        showcaseImages.delete(showcaseId, imageId);
        audits.record(actor, SITE, "showcase-image.delete", "showcase-image",
                composite(showcaseId, imageId), null);
    }

    private static String composite(Object first, Object second) {
        return first + "/" + second;
    }
}
