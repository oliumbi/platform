package ch.oliumbi.platform.zelglihof.newsletter.campaign;

import ch.oliumbi.platform.identity.api.AccountService;
import ch.oliumbi.platform.identity.api.ActorResponse;
import ch.oliumbi.platform.identity.api.AuditRecorder;
import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import ch.oliumbi.platform.zelglihof.publicread.PageResponse;
import jakarta.validation.Valid;
import java.util.UUID;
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

@RestController("zelglihofCampaignStudioController")
@RequestMapping("/api/v1/studio/zelglihof/campaigns")
public class CampaignStudioController {

    private static final String SITE = "zelglihof";
    private static final String ADMIN_PERMISSION = "studio.admin";

    private final CampaignService campaigns;
    private final AccountService accounts;
    private final IdentityAuthorization authorization;
    private final AuditRecorder audits;

    public CampaignStudioController(CampaignService campaigns,
                                    AccountService accounts,
                                    IdentityAuthorization authorization,
                                    AuditRecorder audits) {
        this.campaigns = campaigns;
        this.accounts = accounts;
        this.authorization = authorization;
        this.audits = audits;
    }

    @GetMapping
    public PageResponse<CampaignResponse> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status) {
        this.authorization.requireManager(authorization, SITE);
        return campaigns.list(page, size, search, status);
    }

    @GetMapping("/{id}")
    public CampaignResponse get(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireManager(authorization, SITE);
        return campaigns.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CampaignResponse create(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody CampaignRequest request) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var created = campaigns.create(request);
        audits.record(actor, SITE, "campaign.create", "campaign", created.id().toString(), null);
        return created;
    }

    @PutMapping("/{id}")
    public CampaignResponse update(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody CampaignUpdateRequest request) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var updated = campaigns.update(id, request);
        audits.record(actor, SITE, "campaign.update", "campaign", id.toString(), null);
        return updated;
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        var actor = this.authorization.requireManager(authorization, SITE);
        campaigns.delete(id);
        audits.record(actor, SITE, "campaign.delete", "campaign", id.toString(), null);
    }

    @PostMapping("/{id}/send")
    public CampaignSendResponse send(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody CampaignSendRequest request) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var result = campaigns.send(id, request.updatedAt());
        if ("queued".equals(result.outcome())) {
            audits.record(actor, SITE, "campaign.send", "campaign", id.toString(),
                    result.count() + " recipients");
        }
        return result;
    }

    @PostMapping("/{id}/test")
    public CampaignTestResponse test(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var email = accounts.get(actor.id()).account().email();
        var result = campaigns.test(id, email);
        audits.record(actor, SITE, "campaign.test", "campaign", id.toString(), "test send");
        return result;
    }

    @GetMapping("/{id}/delivery")
    public CampaignDeliveryResponse delivery(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        var actor = this.authorization.requireManager(authorization, SITE);
        return campaigns.delivery(id, isAdmin(actor));
    }

    private static boolean isAdmin(ActorResponse actor) {
        return actor.permissions() != null && actor.permissions().contains(ADMIN_PERMISSION);
    }
}
