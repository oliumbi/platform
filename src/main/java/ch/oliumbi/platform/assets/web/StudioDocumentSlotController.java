package ch.oliumbi.platform.assets.web;

import ch.oliumbi.platform.assets.api.DocumentSlotAssignRequest;
import ch.oliumbi.platform.assets.api.DocumentSlotResponse;
import ch.oliumbi.platform.assets.service.DocumentService;
import ch.oliumbi.platform.assets.service.DocumentSlotService;
import ch.oliumbi.platform.identity.api.AuditRecorder;
import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/studio/assets/document-slots")
public class StudioDocumentSlotController {
    private final DocumentSlotService service;
    private final DocumentService documentService;
    private final AuditRecorder audits;
    private final IdentityAuthorization authorization;

    public StudioDocumentSlotController(
            DocumentSlotService service,
            DocumentService documentService,
            AuditRecorder audits,
            IdentityAuthorization authorization) {
        this.service = service;
        this.documentService = documentService;
        this.audits = audits;
        this.authorization = authorization;
    }

    @GetMapping
    public List<DocumentSlotResponse> list(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(required = false) String site) {
        this.authorization.requireManager(authorization, site);
        return service.list(AssetRequests.requireSite(site));
    }

    @PostMapping("/{key}")
    public DocumentSlotResponse assign(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable String key,
            @RequestParam(required = false) String site,
            @Valid @RequestBody DocumentSlotAssignRequest request) {
        var actor = this.authorization.requireManager(authorization, site);
        var scope = AssetRequests.requireSite(site);
        var assigned = service.assign(scope, key, request.documentId());
        var filename = documentService.get(request.documentId(), scope).filename();
        audits.record(actor, scope, "document_slot.assign", "document_slot", key, filename);
        return assigned;
    }

    @DeleteMapping("/{key}")
    public DocumentSlotResponse clear(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable String key,
            @RequestParam(required = false) String site) {
        var actor = this.authorization.requireManager(authorization, site);
        var scope = AssetRequests.requireSite(site);
        var cleared = service.clear(scope, key);
        audits.record(actor, scope, "document_slot.clear", "document_slot", key, null);
        return cleared;
    }
}
