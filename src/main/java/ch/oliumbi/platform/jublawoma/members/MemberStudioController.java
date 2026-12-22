package ch.oliumbi.platform.jublawoma.members;

import ch.oliumbi.platform.identity.api.AuditRecorder;
import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import ch.oliumbi.platform.jublawoma.members.MemberModels.MemberInput;
import ch.oliumbi.platform.jublawoma.members.MemberModels.MemberResponse;
import ch.oliumbi.platform.jublawoma.members.MemberModels.MemberUpdate;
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

@RestController("jublawomaMemberStudioController")
@RequestMapping("/api/v1/studio/jublawoma/members")
public class MemberStudioController {

    private static final String SITE = "jublawoma";

    private final IdentityAuthorization authorization;
    private final MemberStudioService members;
    private final AuditRecorder audits;

    public MemberStudioController(IdentityAuthorization authorization,
                                  MemberStudioService members,
                                  AuditRecorder audits) {
        this.authorization = authorization;
        this.members = members;
        this.audits = audits;
    }

    @GetMapping
    public PagedModel<MemberResponse> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        this.authorization.requireManager(authorization, SITE);
        return members.list(page, size, search, sort);
    }

    @GetMapping("/{id}")
    public MemberResponse get(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireManager(authorization, SITE);
        return members.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MemberResponse create(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody MemberInput body) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var created = members.create(body);
        audits.record(actor, SITE, "member.create", "member", created.id(), null);
        return created;
    }

    @PutMapping("/{id}")
    public MemberResponse update(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody MemberUpdate body) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var updated = members.update(id, body.values(), body.updatedAt());
        audits.record(actor, SITE, "member.update", "member", id.toString(), null);
        return updated;
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        var actor = this.authorization.requireManager(authorization, SITE);
        members.delete(id);
        audits.record(actor, SITE, "member.delete", "member", id.toString(), null);
    }
}
