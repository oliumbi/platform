package ch.oliumbi.platform.unclet.inquiries;

import ch.oliumbi.platform.identity.api.AuditRecorder;
import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import ch.oliumbi.platform.unclet.inquiries.InquiryStudioModels.InquiryResponse;
import ch.oliumbi.platform.unclet.inquiries.InquiryStudioModels.InquiryUpdate;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController("uncletInquiryStudioController")
@RequestMapping("/api/v1/studio/unclet/inquiries")
public class InquiryStudioController {

    private static final String SITE = "unclet";

    private final InquiryStudioService inquiries;
    private final IdentityAuthorization identity;
    private final AuditRecorder audits;

    public InquiryStudioController(InquiryStudioService inquiries,
                                   IdentityAuthorization identity,
                                   AuditRecorder audits) {
        this.inquiries = inquiries;
        this.identity = identity;
        this.audits = audits;
    }

    @GetMapping
    public PagedModel<InquiryResponse> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        identity.requireManager(authorization, SITE);
        return inquiries.list(page, size, search, sort);
    }

    @GetMapping("/{id}")
    public InquiryResponse get(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        identity.requireManager(authorization, SITE);
        return inquiries.get(id);
    }

    @PutMapping("/{id}")
    public InquiryResponse update(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody InquiryUpdate body) {
        var actor = identity.requireManager(authorization, SITE);
        var updated = inquiries.update(id, body.values(), body.updatedAt());
        audits.record(actor, SITE, "inquiry.update", "inquiry", id.toString(), updated.status());
        return updated;
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        var actor = identity.requireManager(authorization, SITE);
        inquiries.delete(id);
        audits.record(actor, SITE, "inquiry.delete", "inquiry", id.toString(), null);
    }
}
