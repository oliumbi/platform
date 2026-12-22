package ch.oliumbi.platform.assets;

import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class DocumentSlotController {
    private final DocumentSlotService service;
    private final ContentResponse contentResponse;

    public DocumentSlotController(DocumentSlotService service, ContentResponse contentResponse) {
        this.service = service;
        this.contentResponse = contentResponse;
    }

    @GetMapping("/public/jublawoma/documents/{slot}")
    public ResponseEntity<Resource> publicContent(@PathVariable String slot, WebRequest webRequest) {
        return contentResponse.create(service.publicContent(slot), false, webRequest);
    }

    @GetMapping("/admin/assets/document-slots")
    public List<DocumentSlotResponse> list(@RequestParam(required = false) String site) {
        return service.list(AssetRequests.requireSite(site));
    }

    @PostMapping("/admin/assets/document-slots/{key}")
    public DocumentSlotResponse assign(@PathVariable String key, @RequestParam(required = false) String site,
                                       @Valid @RequestBody DocumentSlotAssignRequest request) {
        return service.assign(AssetRequests.requireSite(site), key, request.documentId());
    }

    @DeleteMapping("/admin/assets/document-slots/{key}")
    public DocumentSlotResponse clear(@PathVariable String key, @RequestParam(required = false) String site) {
        return service.clear(AssetRequests.requireSite(site), key);
    }
}
