package ch.oliumbi.platform.zelglihof.reservations;

import ch.oliumbi.platform.identity.api.AuditRecorder;
import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import ch.oliumbi.platform.zelglihof.reservations.ProductReservationStudioModels.ProductReservationResponse;
import ch.oliumbi.platform.zelglihof.reservations.ProductReservationStudioModels.ReservationCancelRequest;
import ch.oliumbi.platform.zelglihof.reservations.ProductReservationStudioModels.ReservationUpdate;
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

@RestController("zelglihofReservationStudioController")
@RequestMapping("/api/v1/studio/zelglihof/product-reservations")
public class ReservationStudioController {

    private static final String SITE = "zelglihof";

    private final ProductReservationStudioService reservations;
    private final IdentityAuthorization authorization;
    private final AuditRecorder audits;

    public ReservationStudioController(ProductReservationStudioService reservations,
                                       IdentityAuthorization authorization,
                                       AuditRecorder audits) {
        this.reservations = reservations;
        this.authorization = authorization;
        this.audits = audits;
    }

    @GetMapping
    public PagedModel<ProductReservationResponse> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String productId,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        this.authorization.requireManager(authorization, SITE);
        return reservations.list(productId, page, size, search, sort);
    }

    @GetMapping("/{id}")
    public ProductReservationResponse get(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireManager(authorization, SITE);
        return reservations.get(id);
    }

    @PutMapping("/{id}")
    public ProductReservationResponse update(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody ReservationUpdate request) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var updated = reservations.updateStatus(id, request.values(), request.updatedAt());
        audits.record(actor, SITE, "reservation.update", "product-reservation", id.toString(),
                updated.status());
        return updated;
    }

    @PostMapping("/{id}/cancel")
    public ProductReservationResponse cancel(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody ReservationCancelRequest request) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var cancelled = reservations.cancel(id, request, actor.name());
        audits.record(actor, SITE, "reservation.cancel", "product-reservation", id.toString(), null);
        return cancelled;
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        var actor = this.authorization.requireManager(authorization, SITE);
        reservations.delete(id);
        audits.record(actor, SITE, "reservation.delete", "product-reservation", id.toString(), null);
    }
}
