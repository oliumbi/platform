package ch.oliumbi.platform.zelglihof;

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
@RequestMapping("/api/v1/admin/zelglihof/subscribers")
public class AdminSubscriberController {

    private final SubscriberService subscribers;
    private final NewsletterService newsletter;
    private final ZelglihofAuthorization authorization;

    public AdminSubscriberController(SubscriberService subscribers,
                                     NewsletterService newsletter,
                                     ZelglihofAuthorization authorization) {
        this.subscribers = subscribers;
        this.newsletter = newsletter;
        this.authorization = authorization;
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
        this.authorization.requireManager(authorization);
        subscribers.delete(id);
    }

    @PostMapping("/confirmation-requests")
    public SubscriptionResponse requestConfirmation(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody SubscriberEmailRequest request) {
        this.authorization.requireManager(authorization);
        return newsletter.request(request.email(), null);
    }

    @PostMapping("/{id}/unsubscribe")
    public UnsubscribeResponse unsubscribe(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireManager(authorization);
        return newsletter.unsubscribeById(id);
    }

    @PutMapping("/{id}/email")
    public CorrectionResponse correctEmail(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody SubscriberEmailRequest request) {
        this.authorization.requireManager(authorization);
        return subscribers.correctEmail(id, request.email());
    }
}
