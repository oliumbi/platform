package ch.oliumbi.platform.jublawoma.donations;

import ch.oliumbi.platform.identity.api.AuditRecorder;
import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import ch.oliumbi.platform.jublawoma.donations.DonationItemModels.DonationItemInput;
import ch.oliumbi.platform.jublawoma.donations.DonationItemModels.DonationItemResponse;
import ch.oliumbi.platform.jublawoma.donations.DonationItemModels.DonationItemUpdate;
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

@RestController("jublawomaDonationItemStudioController")
@RequestMapping("/api/v1/studio/jublawoma/donation-items")
public class DonationItemStudioController {

    private static final String SITE = "jublawoma";

    private final IdentityAuthorization authorization;
    private final DonationItemStudioService donationItems;
    private final AuditRecorder audits;

    public DonationItemStudioController(IdentityAuthorization authorization,
                                        DonationItemStudioService donationItems,
                                        AuditRecorder audits) {
        this.authorization = authorization;
        this.donationItems = donationItems;
        this.audits = audits;
    }

    @GetMapping
    public PagedModel<DonationItemResponse> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String donationId,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        this.authorization.requireManager(authorization, SITE);
        return donationItems.list(donationId, page, size, search, sort);
    }

    @GetMapping("/{id}")
    public DonationItemResponse get(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireManager(authorization, SITE);
        return donationItems.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DonationItemResponse create(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody DonationItemInput body) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var created = donationItems.create(body);
        audits.record(actor, SITE, "donation-item.create", "donation-item", created.id(), null);
        return created;
    }

    @PutMapping("/{id}")
    public DonationItemResponse update(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody DonationItemUpdate body) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var updated = donationItems.update(id, body.values(), body.updatedAt());
        audits.record(actor, SITE, "donation-item.update", "donation-item", id.toString(), null);
        return updated;
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        var actor = this.authorization.requireManager(authorization, SITE);
        donationItems.delete(id);
        audits.record(actor, SITE, "donation-item.delete", "donation-item", id.toString(), null);
    }
}
