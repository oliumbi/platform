package ch.oliumbi.platform.jublawoma.events;

import ch.oliumbi.platform.identity.api.AuditRecorder;
import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import ch.oliumbi.platform.jublawoma.events.EventModels.EventInput;
import ch.oliumbi.platform.jublawoma.events.EventModels.EventResponse;
import ch.oliumbi.platform.jublawoma.events.EventModels.EventUpdate;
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

@RestController("jublawomaEventStudioController")
@RequestMapping("/api/v1/studio/jublawoma/events")
public class EventStudioController {

    private static final String SITE = "jublawoma";

    private final IdentityAuthorization authorization;
    private final EventStudioService events;
    private final AuditRecorder audits;

    public EventStudioController(IdentityAuthorization authorization,
                                 EventStudioService events,
                                 AuditRecorder audits) {
        this.authorization = authorization;
        this.events = events;
        this.audits = audits;
    }

    @GetMapping
    public PagedModel<EventResponse> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        this.authorization.requireManager(authorization, SITE);
        return events.list(page, size, search, sort);
    }

    @GetMapping("/{id}")
    public EventResponse get(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireManager(authorization, SITE);
        return events.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EventResponse create(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody EventInput body) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var created = events.create(body);
        audits.record(actor, SITE, "event.create", "event", created.id(), null);
        return created;
    }

    @PutMapping("/{id}")
    public EventResponse update(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody EventUpdate body) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var updated = events.update(id, body.values(), body.updatedAt());
        audits.record(actor, SITE, "event.update", "event", id.toString(), null);
        return updated;
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        var actor = this.authorization.requireManager(authorization, SITE);
        events.delete(id);
        audits.record(actor, SITE, "event.delete", "event", id.toString(), null);
    }
}
