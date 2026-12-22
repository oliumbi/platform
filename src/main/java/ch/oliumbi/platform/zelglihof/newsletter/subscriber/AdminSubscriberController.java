package ch.oliumbi.platform.zelglihof.newsletter.subscriber;

import ch.oliumbi.platform.identity.api.AuditRecorder;
import ch.oliumbi.platform.zelglihof.admin.ZelglihofAuthorization;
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

@RestController
@RequestMapping("/api/v1/admin/zelglihof/subscribers")
public class AdminSubscriberController {

    private static final String AUDIT_SITE = "zelglihof";

    private final SubscriberService subscribers;
    private final NewsletterService newsletter;
    private final ZelglihofAuthorization authorization;
    private final AuditRecorder audits;

    public AdminSubscriberController(SubscriberService subscribers,
                                     NewsletterService newsletter,
                                     ZelglihofAuthorization authorization,
                                     AuditRecorder audits) {
        this.subscribers = subscribers;
        this.newsletter = newsletter;
        this.authorization = authorization;
        this.audits = audits;
    }

    @GetMapping
    public PageResponse<SubscriberResponse> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status) {
        this.authorization.requireManager(authorization);
        return subscribers.list(page, size, search, status);
    }

    @GetMapping("/{id}")
    public SubscriberResponse get(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireManager(authorization);
        return subscribers.get(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        var actor = this.authorization.requireManager(authorization);
        subscribers.delete(id);
        audits.record(actor, AUDIT_SITE, "subscriber.delete", "subscriber", id.toString(), null);
    }

    @PostMapping("/confirmation-requests")
    public SubscriptionResponse requestConfirmation(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody SubscriberEmailRequest request) {
        var actor = this.authorization.requireManager(authorization);
        var result = newsletter.request(request.email(), null);
        audits.record(actor, AUDIT_SITE, "subscriber.request-confirmation", "subscriber", null,
                request.email().trim().toLowerCase(java.util.Locale.ROOT));
        return result;
    }

    @PostMapping("/{id}/unsubscribe")
    public UnsubscribeResponse unsubscribe(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        var actor = this.authorization.requireManager(authorization);
        var result = newsletter.unsubscribeById(id);
        audits.record(actor, AUDIT_SITE, "subscriber.unsubscribe", "subscriber", id.toString(), null);
        return result;
    }

    @PutMapping("/{id}/email")
    public CorrectionResponse correctEmail(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody SubscriberEmailRequest request) {
        var actor = this.authorization.requireManager(authorization);
        var result = subscribers.correctEmail(id, request.email());
        if ("corrected".equals(result.outcome())) {
            audits.record(actor, AUDIT_SITE, "subscriber.correct-email", "subscriber", id.toString(), null);
        }
        return result;
    }
}
