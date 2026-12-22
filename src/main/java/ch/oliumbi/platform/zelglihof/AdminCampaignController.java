package ch.oliumbi.platform.zelglihof;

import ch.oliumbi.platform.identity.AccountService;
import jakarta.validation.Valid;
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

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/zelglihof/campaigns")
public class AdminCampaignController {

    private final CampaignService campaigns;
    private final AccountService accounts;
    private final ZelglihofAuthorization authorization;

    public AdminCampaignController(CampaignService campaigns,
                                   AccountService accounts,
                                   ZelglihofAuthorization authorization) {
        this.campaigns = campaigns;
        this.accounts = accounts;
        this.authorization = authorization;
    }

    @GetMapping
    public PageResponse<CampaignResponse> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status) {
        this.authorization.requireManager(authorization);
        return campaigns.list(page, size, search, status);
    }

    @GetMapping("/{id}")
    public CampaignResponse get(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireManager(authorization);
        return campaigns.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CampaignResponse create(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody CampaignRequest request) {
        this.authorization.requireManager(authorization);
        return campaigns.create(request);
    }

    @PutMapping("/{id}")
    public CampaignResponse update(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody CampaignUpdateRequest request) {
        this.authorization.requireManager(authorization);
        return campaigns.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireManager(authorization);
        campaigns.delete(id);
    }

    @PostMapping("/{id}/send")
    public CampaignSendResponse send(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody CampaignSendRequest request) {
        this.authorization.requireManager(authorization);
        return campaigns.send(id, request.updatedAt());
    }

    @PostMapping("/{id}/test")
    public CampaignTestResponse test(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        var actor = this.authorization.requireManager(authorization);
        var email = accounts.get(actor.id()).account().email();
        return campaigns.test(id, email);
    }

    @GetMapping("/{id}/delivery")
    public CampaignDeliveryResponse delivery(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        var actor = this.authorization.requireManager(authorization);
        return campaigns.delivery(id, ZelglihofAuthorization.isAdmin(actor));
    }
}
