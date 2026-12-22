package ch.oliumbi.platform.jublawoma.stories;

import ch.oliumbi.platform.identity.api.AuditRecorder;
import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import ch.oliumbi.platform.jublawoma.stories.StoryModels.StoryInput;
import ch.oliumbi.platform.jublawoma.stories.StoryModels.StoryResponse;
import ch.oliumbi.platform.jublawoma.stories.StoryModels.StoryUpdate;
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

@RestController("jublawomaStoryStudioController")
@RequestMapping("/api/v1/studio/jublawoma/stories")
public class StoryStudioController {

    private static final String SITE = "jublawoma";

    private final IdentityAuthorization authorization;
    private final StoryStudioService stories;
    private final AuditRecorder audits;

    public StoryStudioController(IdentityAuthorization authorization,
                                 StoryStudioService stories,
                                 AuditRecorder audits) {
        this.authorization = authorization;
        this.stories = stories;
        this.audits = audits;
    }

    @GetMapping
    public PagedModel<StoryResponse> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        this.authorization.requireManager(authorization, SITE);
        return stories.list(page, size, search, sort);
    }

    @GetMapping("/{id}")
    public StoryResponse get(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireManager(authorization, SITE);
        return stories.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StoryResponse create(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody StoryInput body) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var created = stories.create(body);
        audits.record(actor, SITE, "story.create", "story", created.id(), null);
        return created;
    }

    @PutMapping("/{id}")
    public StoryResponse update(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody StoryUpdate body) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var updated = stories.update(id, body.values(), body.updatedAt());
        audits.record(actor, SITE, "story.update", "story", id.toString(), null);
        return updated;
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        var actor = this.authorization.requireManager(authorization, SITE);
        stories.delete(id);
        audits.record(actor, SITE, "story.delete", "story", id.toString(), null);
    }
}
