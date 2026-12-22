package ch.oliumbi.platform.assets.web;

import ch.oliumbi.platform.assets.api.ImageMetaResponse;
import ch.oliumbi.platform.assets.image.ImageService;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;

@RestController
@RequestMapping("/api/v1/public/assets")
public class PublicImageController {
    private final ImageService service;
    private final ContentResponse contentResponse;

    public PublicImageController(ImageService service, ContentResponse contentResponse) {
        this.service = service;
        this.contentResponse = contentResponse;
    }

    @GetMapping("/images/{id}")
    public ResponseEntity<Resource> publicContent(@PathVariable UUID id,
                                                  @RequestParam(defaultValue = "xl") String size, WebRequest webRequest) {
        return contentResponse.create(service.content(id, null, size), false, webRequest);
    }

    @GetMapping("/image-meta")
    public List<ImageMetaResponse> publicMeta(@RequestParam("ids") List<UUID> ids) {
        return service.meta(ids);
    }
}
