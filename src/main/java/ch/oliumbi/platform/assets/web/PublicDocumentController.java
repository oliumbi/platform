package ch.oliumbi.platform.assets.web;

import ch.oliumbi.platform.assets.service.DocumentService;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;

@RestController
@RequestMapping("/api/v1/public/assets/documents")
public class PublicDocumentController {
    private final DocumentService service;
    private final ContentResponse contentResponse;

    public PublicDocumentController(DocumentService service, ContentResponse contentResponse) {
        this.service = service;
        this.contentResponse = contentResponse;
    }

    @GetMapping("/{id}")
    public ResponseEntity<Resource> publicContent(@PathVariable UUID id, WebRequest webRequest) {
        return contentResponse.create(service.publicContent(id), false, webRequest);
    }
}
