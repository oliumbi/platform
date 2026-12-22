package ch.oliumbi.platform.assets;

import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class ImageController {
    private final ImageService service;
    private final AssetUsageService usage;
    private final ContentResponse contentResponse;

    public ImageController(ImageService service, AssetUsageService usage, ContentResponse contentResponse) {
        this.service = service;
        this.usage = usage;
        this.contentResponse = contentResponse;
    }

    @GetMapping("/public/assets/images/{id}")
    public ResponseEntity<Resource> publicContent(@PathVariable UUID id,
                                                  @RequestParam(defaultValue = "xl") String size, WebRequest webRequest) {
        return contentResponse.create(service.content(id, null, size), false, webRequest);
    }

    @GetMapping("/public/assets/image-meta")
    public List<ImageMetaResponse> publicMeta(@RequestParam("ids") List<UUID> ids) {
        return service.meta(ids);
    }

    @GetMapping("/admin/assets/images")
    public PagedModel<ImageResponse> list(@RequestParam(required = false) String site,
                                          @RequestParam(required = false) Boolean visible,
                                          @RequestParam(required = false) String search,
                                          @PageableDefault(size = 50)
                                          @SortDefault(sort = {"createdAt", "id"}, direction = Sort.Direction.DESC) Pageable pageable) {
        return new PagedModel<>(service.list(AssetRequests.requireSite(site), visible, AssetRequests.optionalSearch(search), pageable));
    }

    @PostMapping(value = "/admin/assets/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ImageDetailResponse create(@RequestParam(required = false) String site,
                                      @Valid @RequestPart("metadata") ImageCreateRequest metadata,
                                      @RequestPart("file") MultipartFile file) throws IOException {
        return service.create(AssetRequests.requireSite(site), metadata, file);
    }

    @GetMapping("/admin/assets/images/{id}")
    public ImageDetailResponse get(@PathVariable UUID id, @RequestParam(required = false) String site) {
        return service.get(id, AssetRequests.requireSite(site));
    }

    @GetMapping("/admin/assets/images/{id}/content")
    public ResponseEntity<Resource> content(@PathVariable UUID id, @RequestParam(required = false) String site,
                                            @RequestParam(defaultValue = "xl") String size, WebRequest webRequest) {
        return contentResponse.create(service.content(id, AssetRequests.requireSite(site), size), true, webRequest);
    }

    @PatchMapping("/admin/assets/images/{id}/visibility")
    public ImageResponse visibility(@PathVariable UUID id, @RequestParam(required = false) String site,
                                    @Valid @RequestBody VisibilityRequest request) {
        return service.visibility(id, AssetRequests.requireSite(site), request);
    }

    @PatchMapping("/admin/assets/images/{id}")
    public ImageResponse alt(@PathVariable UUID id, @RequestParam(required = false) String site,
                             @Valid @RequestBody ImageAltRequest request) {
        return service.alt(id, AssetRequests.requireSite(site), request);
    }

    @DeleteMapping("/admin/assets/images/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id, @RequestParam(required = false) String site) {
        service.delete(id, AssetRequests.requireSite(site));
    }

    @GetMapping("/admin/assets/images/{id}/usage")
    public List<AssetUsageEntry> usage(@PathVariable UUID id, @RequestParam(required = false) String site) {
        AssetRequests.requireSite(site);
        return usage.imageUsage(id);
    }
}
