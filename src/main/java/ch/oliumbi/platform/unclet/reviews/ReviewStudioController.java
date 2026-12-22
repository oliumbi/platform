package ch.oliumbi.platform.unclet.reviews;

import ch.oliumbi.platform.identity.api.AuditRecorder;
import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import ch.oliumbi.platform.unclet.reviews.ReviewStudioModels.ReviewInput;
import ch.oliumbi.platform.unclet.reviews.ReviewStudioModels.ReviewResponse;
import ch.oliumbi.platform.unclet.reviews.ReviewStudioModels.ReviewUpdate;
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

@RestController("uncletReviewStudioController")
@RequestMapping("/api/v1/studio/unclet/reviews")
public class ReviewStudioController {

    private static final String SITE = "unclet";

    private final ReviewStudioService reviews;
    private final IdentityAuthorization identity;
    private final AuditRecorder audits;

    public ReviewStudioController(ReviewStudioService reviews,
                                  IdentityAuthorization identity,
                                  AuditRecorder audits) {
        this.reviews = reviews;
        this.identity = identity;
        this.audits = audits;
    }

    @GetMapping
    public PagedModel<ReviewResponse> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        identity.requireManager(authorization, SITE);
        return reviews.list(page, size, search, sort);
    }

    @GetMapping("/{id}")
    public ReviewResponse get(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        identity.requireManager(authorization, SITE);
        return reviews.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewResponse create(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody ReviewInput body) {
        var actor = identity.requireManager(authorization, SITE);
        var created = reviews.create(body);
        audits.record(actor, SITE, "review.create", "review", created.id(), null);
        return created;
    }

    @PutMapping("/{id}")
    public ReviewResponse update(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody ReviewUpdate body) {
        var actor = identity.requireManager(authorization, SITE);
        var updated = reviews.update(id, body.values(), body.updatedAt());
        audits.record(actor, SITE, "review.update", "review", id.toString(), updated.visible() ? "public" : "hidden");
        return updated;
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        var actor = identity.requireManager(authorization, SITE);
        reviews.delete(id);
        audits.record(actor, SITE, "review.delete", "review", id.toString(), null);
    }
}
