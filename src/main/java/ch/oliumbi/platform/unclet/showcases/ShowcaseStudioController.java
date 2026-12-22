package ch.oliumbi.platform.unclet.showcases;

import ch.oliumbi.platform.identity.api.AuditRecorder;
import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import ch.oliumbi.platform.unclet.showcases.ShowcaseStudioModels.ShowcaseInput;
import ch.oliumbi.platform.unclet.showcases.ShowcaseStudioModels.ShowcaseResponse;
import ch.oliumbi.platform.unclet.showcases.ShowcaseStudioModels.ShowcaseUpdate;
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

@RestController("uncletShowcaseStudioController")
@RequestMapping("/api/v1/studio/unclet/showcases")
public class ShowcaseStudioController {

    private static final String SITE = "unclet";

    private final ShowcaseStudioService showcases;
    private final IdentityAuthorization identity;
    private final AuditRecorder audits;

    public ShowcaseStudioController(ShowcaseStudioService showcases,
                                    IdentityAuthorization identity,
                                    AuditRecorder audits) {
        this.showcases = showcases;
        this.identity = identity;
        this.audits = audits;
    }

    @GetMapping
    public PagedModel<ShowcaseResponse> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        identity.requireManager(authorization, SITE);
        return showcases.list(page, size, search, sort);
    }

    @GetMapping("/{id}")
    public ShowcaseResponse get(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        identity.requireManager(authorization, SITE);
        return showcases.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ShowcaseResponse create(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody ShowcaseInput body) {
        var actor = identity.requireManager(authorization, SITE);
        var created = showcases.create(body);
        audits.record(actor, SITE, "showcase.create", "showcase", created.id(), null);
        return created;
    }

    @PutMapping("/{id}")
    public ShowcaseResponse update(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody ShowcaseUpdate body) {
        var actor = identity.requireManager(authorization, SITE);
        var updated = showcases.update(id, body.values(), body.updatedAt());
        audits.record(actor, SITE, "showcase.update", "showcase", id.toString(), null);
        return updated;
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        var actor = identity.requireManager(authorization, SITE);
        showcases.delete(id);
        audits.record(actor, SITE, "showcase.delete", "showcase", id.toString(), null);
    }
}
