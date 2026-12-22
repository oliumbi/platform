package ch.oliumbi.platform.assets.web;

import ch.oliumbi.platform.assets.service.DocumentSlotService;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;

@RestController
@RequestMapping("/api/v1/public/jublawoma/documents")
public class PublicDocumentSlotController {
    private final DocumentSlotService service;
    private final ContentResponse contentResponse;

    public PublicDocumentSlotController(DocumentSlotService service, ContentResponse contentResponse) {
        this.service = service;
        this.contentResponse = contentResponse;
    }

    @GetMapping("/{slot}")
    public ResponseEntity<Resource> publicContent(@PathVariable String slot, WebRequest webRequest) {
        return contentResponse.create(service.publicContent(slot), false, webRequest);
    }
}
