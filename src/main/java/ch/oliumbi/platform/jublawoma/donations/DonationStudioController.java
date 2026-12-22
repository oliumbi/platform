package ch.oliumbi.platform.jublawoma.donations;

import ch.oliumbi.platform.identity.api.AuditRecorder;
import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import ch.oliumbi.platform.jublawoma.donations.DonationModels.DonationInput;
import ch.oliumbi.platform.jublawoma.donations.DonationModels.DonationResponse;
import ch.oliumbi.platform.jublawoma.donations.DonationModels.DonationUpdate;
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

@RestController("jublawomaDonationStudioController")
@RequestMapping("/api/v1/studio/jublawoma/donations")
public class DonationStudioController {

    private static final String SITE = "jublawoma";

    private final IdentityAuthorization authorization;
    private final DonationStudioService donations;
    private final AuditRecorder audits;

    public DonationStudioController(IdentityAuthorization authorization,
                                    DonationStudioService donations,
                                    AuditRecorder audits) {
        this.authorization = authorization;
        this.donations = donations;
        this.audits = audits;
    }

    @GetMapping
    public PagedModel<DonationResponse> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        this.authorization.requireManager(authorization, SITE);
        return donations.list(page, size, search, sort);
    }

    @GetMapping("/{id}")
    public DonationResponse get(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireManager(authorization, SITE);
        return donations.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DonationResponse create(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody DonationInput body) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var created = donations.create(body);
        audits.record(actor, SITE, "donation.create", "donation", created.id(), null);
        return created;
    }

    @PutMapping("/{id}")
    public DonationResponse update(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody DonationUpdate body) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var updated = donations.update(id, body.values(), body.updatedAt());
        audits.record(actor, SITE, "donation.update", "donation", id.toString(), null);
        return updated;
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        var actor = this.authorization.requireManager(authorization, SITE);
        donations.delete(id);
        audits.record(actor, SITE, "donation.delete", "donation", id.toString(), null);
    }
}
