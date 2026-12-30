package ch.oliumbi.platform.assets.web;

import ch.oliumbi.platform.assets.api.AssetUsageEntry;
import ch.oliumbi.platform.assets.api.ImageAltRequest;
import ch.oliumbi.platform.assets.api.ImageCreateRequest;
import ch.oliumbi.platform.assets.api.ImageDetailResponse;
import ch.oliumbi.platform.assets.api.ImageResponse;
import ch.oliumbi.platform.assets.api.VisibilityRequest;
import ch.oliumbi.platform.assets.image.ImageService;
import ch.oliumbi.platform.assets.service.AssetUsageService;
import ch.oliumbi.platform.identity.api.AuditRecorder;
import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.data.web.SortDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/studio/assets/images")
public class StudioImageController {
    private final ImageService service;
    private final AssetUsageService usage;
    private final ContentResponse contentResponse;
    private final AuditRecorder audits;
    private final IdentityAuthorization authorization;

    public StudioImageController(
            ImageService service,
            AssetUsageService usage,
            ContentResponse contentResponse,
            AuditRecorder audits,
            IdentityAuthorization authorization) {
        this.service = service;
        this.usage = usage;
        this.contentResponse = contentResponse;
        this.audits = audits;
        this.authorization = authorization;
    }

    @GetMapping
    public PagedModel<ImageResponse> list(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(required = false) String site,
            @RequestParam(required = false) Boolean visible,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 50)
                    @SortDefault(
                            sort = {"createdAt", "id"},
                            direction = Sort.Direction.DESC)
                    Pageable pageable) {
        this.authorization.requireManager(authorization, site);
        return new PagedModel<>(
                service.list(AssetRequests.requireSite(site), visible, AssetRequests.optionalSearch(search), pageable));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ImageDetailResponse create(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(required = false) String site,
            @Valid @RequestPart("metadata") ImageCreateRequest metadata,
            @RequestPart("file") MultipartFile file)
            throws IOException {
        var actor = this.authorization.requireManager(authorization, site);
        var scope = AssetRequests.requireSite(site);
        var created = service.create(scope, metadata, file);
        audits.record(
                actor, scope, "asset.upload", "image", created.image().id().toString(), null);
        return created;
    }

    @GetMapping("/{id}")
    public ImageDetailResponse get(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID id,
            @RequestParam(required = false) String site) {
        this.authorization.requireManager(authorization, site);
        return service.get(id, AssetRequests.requireSite(site));
    }

    @GetMapping("/{id}/content")
    public ResponseEntity<Resource> content(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID id,
            @RequestParam(required = false) String site,
            @RequestParam(defaultValue = "xl") String size,
            WebRequest webRequest) {
        this.authorization.requireManager(authorization, site);
        return contentResponse.create(service.content(id, AssetRequests.requireSite(site), size), true, webRequest);
    }

    @PatchMapping("/{id}/visibility")
    public ImageResponse visibility(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID id,
            @RequestParam(required = false) String site,
            @Valid @RequestBody VisibilityRequest request) {
        var actor = this.authorization.requireManager(authorization, site);
        var scope = AssetRequests.requireSite(site);
        var updated = service.visibility(id, scope, request);
        audits.record(
                actor, scope, "asset.visibility", "image", id.toString(), request.visible() ? "public" : "private");
        return updated;
    }

    @PatchMapping("/{id}")
    public ImageResponse alt(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID id,
            @RequestParam(required = false) String site,
            @Valid @RequestBody ImageAltRequest request) {
        var actor = this.authorization.requireManager(authorization, site);
        var scope = AssetRequests.requireSite(site);
        var updated = service.alt(id, scope, request);
        audits.record(actor, scope, "asset.alt", "image", id.toString(), updated.alt());
        return updated;
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID id,
            @RequestParam(required = false) String site) {
        var actor = this.authorization.requireManager(authorization, site);
        var scope = AssetRequests.requireSite(site);
        service.delete(id, scope);
        audits.record(actor, scope, "asset.delete", "image", id.toString(), null);
    }

    @GetMapping("/{id}/usage")
    public List<AssetUsageEntry> usage(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID id,
            @RequestParam(required = false) String site) {
        this.authorization.requireManager(authorization, site);
        var scope = AssetRequests.requireSite(site);
        return usage.imageUsage(scope, id);
    }
}
