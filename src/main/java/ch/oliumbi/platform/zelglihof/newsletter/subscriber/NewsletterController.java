package ch.oliumbi.platform.zelglihof.newsletter.subscriber;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/zelglihof/newsletter")
public class NewsletterController {

    private final NewsletterService newsletter;

    public NewsletterController(NewsletterService newsletter) {
        this.newsletter = newsletter;
    }

    @PostMapping("/subscriptions")
    public SubscriptionResponse subscribe(@Valid @RequestBody SubscriptionRequest request) {
        return newsletter.request(request.email(), request.website());
    }

    @PostMapping("/confirmations/{token}")
    public ConfirmationResponse confirm(@PathVariable String token) {
        return newsletter.confirm(token);
    }

    @PostMapping("/unsubscribes/{token}")
    public UnsubscribeResponse unsubscribe(@PathVariable String token) {
        return newsletter.unsubscribe(token);
    }
}
