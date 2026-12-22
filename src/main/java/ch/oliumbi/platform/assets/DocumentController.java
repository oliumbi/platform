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
public class DocumentController {
    private final DocumentService service;
    private final AssetUsageService usage;
    private final ContentResponse contentResponse;

    public DocumentController(DocumentService service, AssetUsageService usage, ContentResponse contentResponse) {
        this.service = service;
        this.usage = usage;
        this.contentResponse = contentResponse;
    }

    @GetMapping("/public/assets/documents/{id}")
    public ResponseEntity<Resource> publicContent(@PathVariable UUID id, WebRequest webRequest) {
        return contentResponse.create(service.publicContent(id), false, webRequest);
    }

    @GetMapping("/admin/assets/documents")
    public PagedModel<DocumentResponse> list(@RequestParam(required = false) String site,
                                             @RequestParam(required = false) Boolean visible,
                                             @PageableDefault(size = 50)
                                             @SortDefault(sort = {"createdAt", "id"}, direction = Sort.Direction.DESC) Pageable pageable) {
        return new PagedModel<>(service.list(AssetRequests.requireSite(site), visible, pageable));
    }

    @PostMapping(value = "/admin/assets/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentResponse create(@RequestParam(required = false) String site,
                                   @Valid @RequestPart("metadata") DocumentCreateRequest metadata,
                                   @RequestPart("file") MultipartFile file) throws IOException {
        return service.create(AssetRequests.requireSite(site), metadata, file);
    }

    @GetMapping("/admin/assets/documents/{id}")
    public DocumentResponse get(@PathVariable UUID id, @RequestParam(required = false) String site) {
        return service.get(id, AssetRequests.requireSite(site));
    }

    @GetMapping("/admin/assets/documents/{id}/content")
    public ResponseEntity<Resource> content(@PathVariable UUID id, @RequestParam(required = false) String site,
                                            WebRequest webRequest) {
        return contentResponse.create(service.content(id, AssetRequests.requireSite(site)), true, webRequest);
    }

    @PatchMapping("/admin/assets/documents/{id}/visibility")
    public DocumentResponse visibility(@PathVariable UUID id, @RequestParam(required = false) String site,
                                       @Valid @RequestBody VisibilityRequest request) {
        return service.visibility(id, AssetRequests.requireSite(site), request);
    }

    @DeleteMapping("/admin/assets/documents/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id, @RequestParam(required = false) String site) {
        service.delete(id, AssetRequests.requireSite(site));
    }

    @GetMapping("/admin/assets/documents/{id}/usage")
    public List<AssetUsageEntry> usage(@PathVariable UUID id, @RequestParam(required = false) String site) {
        AssetRequests.requireSite(site);
        return usage.documentUsage(id);
    }
}
