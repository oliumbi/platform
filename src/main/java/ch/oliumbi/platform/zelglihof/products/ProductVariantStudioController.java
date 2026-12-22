package ch.oliumbi.platform.zelglihof.products;

import ch.oliumbi.platform.identity.api.AuditRecorder;
import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import ch.oliumbi.platform.shared.studio.ArchiveRequest;
import ch.oliumbi.platform.zelglihof.products.ProductVariantStudioModels.ProductVariantInput;
import ch.oliumbi.platform.zelglihof.products.ProductVariantStudioModels.ProductVariantResponse;
import ch.oliumbi.platform.zelglihof.products.ProductVariantStudioModels.ProductVariantUpdate;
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

@RestController("zelglihofProductVariantStudioController")
@RequestMapping("/api/v1/studio/zelglihof/product-variants")
public class ProductVariantStudioController {

    private static final String SITE = "zelglihof";

    private final ProductVariantStudioService variants;
    private final IdentityAuthorization authorization;
    private final AuditRecorder audits;

    public ProductVariantStudioController(ProductVariantStudioService variants,
                                          IdentityAuthorization authorization,
                                          AuditRecorder audits) {
        this.variants = variants;
        this.authorization = authorization;
        this.audits = audits;
    }

    @GetMapping
    public PagedModel<ProductVariantResponse> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String productId,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        this.authorization.requireManager(authorization, SITE);
        return variants.list(productId, page, size, search, sort);
    }

    @GetMapping("/{id}")
    public ProductVariantResponse get(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireManager(authorization, SITE);
        return variants.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductVariantResponse create(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody ProductVariantInput request) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var created = variants.create(request);
        audits.record(actor, SITE, "product-variant.create", "product-variant", created.id(), null);
        return created;
    }

    @PutMapping("/{id}")
    public ProductVariantResponse update(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody ProductVariantUpdate request) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var updated = variants.update(id, request.values(), request.updatedAt());
        audits.record(actor, SITE, "product-variant.update", "product-variant", id.toString(), null);
        return updated;
    }

    @PostMapping("/{id}/archive")
    public ProductVariantResponse archive(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody ArchiveRequest request) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var archived = variants.archive(id, request.updatedAt(), actor.name());
        audits.record(actor, SITE, "product-variant.archive", "product-variant", id.toString(), null);
        return archived;
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        var actor = this.authorization.requireManager(authorization, SITE);
        variants.delete(id);
        audits.record(actor, SITE, "product-variant.delete", "product-variant", id.toString(), null);
    }
}
