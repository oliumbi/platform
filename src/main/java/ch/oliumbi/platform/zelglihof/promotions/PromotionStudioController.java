package ch.oliumbi.platform.zelglihof.promotions;

import ch.oliumbi.platform.identity.api.AuditRecorder;
import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import ch.oliumbi.platform.zelglihof.promotions.PromotionStudioModels.PromotionInput;
import ch.oliumbi.platform.zelglihof.promotions.PromotionStudioModels.PromotionResponse;
import ch.oliumbi.platform.zelglihof.promotions.PromotionStudioModels.PromotionUpdate;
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

@RestController("zelglihofPromotionStudioController")
@RequestMapping("/api/v1/studio/zelglihof/promotions")
public class PromotionStudioController {

    private static final String SITE = "zelglihof";

    private final ZelglihofPromotionStudioService promotions;
    private final IdentityAuthorization authorization;
    private final AuditRecorder audits;

    public PromotionStudioController(ZelglihofPromotionStudioService promotions,
                                     IdentityAuthorization authorization,
                                     AuditRecorder audits) {
        this.promotions = promotions;
        this.authorization = authorization;
        this.audits = audits;
    }

    @GetMapping
    public PagedModel<PromotionResponse> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        this.authorization.requireManager(authorization, SITE);
        return promotions.list(page, size, search, sort);
    }

    @GetMapping("/{id}")
    public PromotionResponse get(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireManager(authorization, SITE);
        return promotions.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PromotionResponse create(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody PromotionInput request) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var created = promotions.create(request);
        audits.record(actor, SITE, "promotion.create", "promotion", created.id(), null);
        return created;
    }

    @PutMapping("/{id}")
    public PromotionResponse update(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody PromotionUpdate request) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var updated = promotions.update(id, request.values(), request.updatedAt());
        audits.record(actor, SITE, "promotion.update", "promotion", id.toString(), null);
        return updated;
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        var actor = this.authorization.requireManager(authorization, SITE);
        promotions.delete(id);
        audits.record(actor, SITE, "promotion.delete", "promotion", id.toString(), null);
    }
}
