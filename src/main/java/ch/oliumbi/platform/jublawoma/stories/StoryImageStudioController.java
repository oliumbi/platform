package ch.oliumbi.platform.jublawoma.stories;

import ch.oliumbi.platform.identity.api.AuditRecorder;
import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import ch.oliumbi.platform.jublawoma.stories.StoryImageModels.StoryImageInput;
import ch.oliumbi.platform.jublawoma.stories.StoryImageModels.StoryImageResponse;
import ch.oliumbi.platform.jublawoma.stories.StoryImageModels.StoryImageUpdate;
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

@RestController("jublawomaStoryImageStudioController")
@RequestMapping("/api/v1/studio/jublawoma/story-images")
public class StoryImageStudioController {

    private static final String SITE = "jublawoma";

    private final IdentityAuthorization authorization;
    private final StoryImageStudioService storyImages;
    private final AuditRecorder audits;

    public StoryImageStudioController(IdentityAuthorization authorization,
                                      StoryImageStudioService storyImages,
                                      AuditRecorder audits) {
        this.authorization = authorization;
        this.storyImages = storyImages;
        this.audits = audits;
    }

    @GetMapping
    public PagedModel<StoryImageResponse> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String storyId,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        this.authorization.requireManager(authorization, SITE);
        return storyImages.list(storyId, page, size, search, sort);
    }

    @GetMapping("/{storyId}/{imageId}")
    public StoryImageResponse get(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID storyId,
            @PathVariable UUID imageId) {
        this.authorization.requireManager(authorization, SITE);
        return storyImages.get(storyId, imageId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StoryImageResponse create(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody StoryImageInput body) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var created = storyImages.create(body);
        audits.record(actor, SITE, "story-image.create", "story-image",
                composite(created.storyId(), created.imageId()), null);
        return created;
    }

    @PutMapping("/{storyId}/{imageId}")
    public StoryImageResponse update(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID storyId,
            @PathVariable UUID imageId,
            @Valid @RequestBody StoryImageUpdate body) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var updated = storyImages.update(storyId, imageId, body.values(), body.updatedAt());
        audits.record(actor, SITE, "story-image.update", "story-image",
                composite(storyId, imageId), null);
        return updated;
    }

    @DeleteMapping("/{storyId}/{imageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID storyId,
            @PathVariable UUID imageId) {
        var actor = this.authorization.requireManager(authorization, SITE);
        storyImages.delete(storyId, imageId);
        audits.record(actor, SITE, "story-image.delete", "story-image",
                composite(storyId, imageId), null);
    }

    private static String composite(Object first, Object second) {
        return first + "/" + second;
    }
}
