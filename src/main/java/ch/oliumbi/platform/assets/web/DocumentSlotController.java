package ch.oliumbi.platform.assets.web;

import ch.oliumbi.platform.assets.api.DocumentSlotAssignRequest;
import ch.oliumbi.platform.assets.api.DocumentSlotResponse;
import ch.oliumbi.platform.assets.service.DocumentService;
import ch.oliumbi.platform.assets.service.DocumentSlotService;
import ch.oliumbi.platform.identity.api.AuditRecorder;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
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

@RestController
@RequestMapping("/api/v1")
public class DocumentSlotController {
    private final DocumentSlotService service;
    private final DocumentService documentService;
    private final ContentResponse contentResponse;
    private final AuditRecorder audits;

    public DocumentSlotController(DocumentSlotService service, DocumentService documentService,
                                  ContentResponse contentResponse, AuditRecorder audits) {
        this.service = service;
        this.documentService = documentService;
        this.contentResponse = contentResponse;
        this.audits = audits;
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
    public DocumentSlotResponse assign(HttpServletRequest httpRequest, @PathVariable String key,
                                       @RequestParam(required = false) String site,
                                       @Valid @RequestBody DocumentSlotAssignRequest request) {
        var actor = AdminAssetsAuthorization.requireActor(httpRequest);
        var scope = AssetRequests.requireSite(site);
        var assigned = service.assign(scope, key, request.documentId());
        var filename = documentService.get(request.documentId(), scope).filename();
        audits.record(actor, scope, "document_slot.assign", "document_slot", key, filename);
        return assigned;
    }

    @DeleteMapping("/admin/assets/document-slots/{key}")
    public DocumentSlotResponse clear(HttpServletRequest httpRequest, @PathVariable String key,
                                      @RequestParam(required = false) String site) {
        var actor = AdminAssetsAuthorization.requireActor(httpRequest);
        var scope = AssetRequests.requireSite(site);
        var cleared = service.clear(scope, key);
        audits.record(actor, scope, "document_slot.clear", "document_slot", key, null);
        return cleared;
    }
}
