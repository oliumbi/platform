package ch.oliumbi.platform.zelglihof.admin;

import ch.oliumbi.platform.identity.api.AuditRecorder;
import ch.oliumbi.platform.zelglihof.articles.ArticleAdminModels.ArticleInput;
import ch.oliumbi.platform.zelglihof.articles.ArticleAdminModels.ArticleResponse;
import ch.oliumbi.platform.zelglihof.articles.ArticleAdminModels.ArticleUpdate;
import ch.oliumbi.platform.zelglihof.articles.ArticleAdminService;
import ch.oliumbi.platform.zelglihof.articles.ArticleImageAdminModels.ArticleImageInput;
import ch.oliumbi.platform.zelglihof.articles.ArticleImageAdminModels.ArticleImageResponse;
import ch.oliumbi.platform.zelglihof.articles.ArticleImageAdminModels.ArticleImageUpdate;
import ch.oliumbi.platform.zelglihof.articles.ArticleImageAdminService;
import ch.oliumbi.platform.zelglihof.inquiries.InquiryAdminModels.InquiryResponse;
import ch.oliumbi.platform.zelglihof.inquiries.InquiryAdminModels.InquiryUpdate;
import ch.oliumbi.platform.zelglihof.inquiries.ZelglihofInquiryAdminService;
import ch.oliumbi.platform.zelglihof.products.ProductAdminModels.ProductInput;
import ch.oliumbi.platform.zelglihof.products.ProductAdminModels.ProductResponse;
import ch.oliumbi.platform.zelglihof.products.ProductAdminModels.ProductUpdate;
import ch.oliumbi.platform.zelglihof.products.ProductAdminService;
import ch.oliumbi.platform.zelglihof.products.ProductVariantAdminModels.ProductVariantInput;
import ch.oliumbi.platform.zelglihof.products.ProductVariantAdminModels.ProductVariantResponse;
import ch.oliumbi.platform.zelglihof.products.ProductVariantAdminModels.ProductVariantUpdate;
import ch.oliumbi.platform.zelglihof.products.ProductVariantAdminService;
import ch.oliumbi.platform.zelglihof.promotions.PromotionAdminModels.PromotionInput;
import ch.oliumbi.platform.zelglihof.promotions.PromotionAdminModels.PromotionResponse;
import ch.oliumbi.platform.zelglihof.promotions.PromotionAdminModels.PromotionUpdate;
import ch.oliumbi.platform.zelglihof.promotions.ZelglihofPromotionAdminService;
import ch.oliumbi.platform.zelglihof.reservations.ProductReservationAdminModels.ProductReservationResponse;
import ch.oliumbi.platform.zelglihof.reservations.ProductReservationAdminModels.ReservationCancelRequest;
import ch.oliumbi.platform.zelglihof.reservations.ProductReservationAdminModels.ReservationUpdate;
import ch.oliumbi.platform.zelglihof.reservations.ProductReservationAdminService;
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

@RestController
@RequestMapping("/api/v1/admin/zelglihof")
public class ZelglihofAdminController {

    private static final String AUDIT_SITE = "zelglihof";

    private final ZelglihofPromotionAdminService promotions;
    private final ArticleAdminService articles;
    private final ArticleImageAdminService articleImages;
    private final ProductAdminService products;
    private final ProductVariantAdminService productVariants;
    private final ProductReservationAdminService productReservations;
    private final ZelglihofInquiryAdminService inquiries;
    private final ZelglihofAuthorization authorization;
    private final AuditRecorder audits;

    public ZelglihofAdminController(ZelglihofPromotionAdminService promotions,
                                    ArticleAdminService articles,
                                    ArticleImageAdminService articleImages,
                                    ProductAdminService products,
                                    ProductVariantAdminService productVariants,
                                    ProductReservationAdminService productReservations,
                                    ZelglihofInquiryAdminService inquiries,
                                    ZelglihofAuthorization authorization,
                                    AuditRecorder audits) {
        this.promotions = promotions;
        this.articles = articles;
        this.articleImages = articleImages;
        this.products = products;
        this.productVariants = productVariants;
        this.productReservations = productReservations;
        this.inquiries = inquiries;
        this.authorization = authorization;
        this.audits = audits;
    }

    @GetMapping("/promotions")
    public PagedModel<PromotionResponse> listPromotions(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        this.authorization.requireManager(authorization);
        return promotions.list(page, size, search, sort);
    }

    @GetMapping("/promotions/{id}")
    public PromotionResponse getPromotion(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireManager(authorization);
        return promotions.get(id);
    }

    @PostMapping("/promotions")
    @ResponseStatus(HttpStatus.CREATED)
    public PromotionResponse createPromotion(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody PromotionInput request) {
        var actor = this.authorization.requireManager(authorization);
        var created = promotions.create(request);
        audits.record(actor, AUDIT_SITE, "promotion.create", "promotion", created.id(), null);
        return created;
    }

    @PutMapping("/promotions/{id}")
    public PromotionResponse updatePromotion(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody PromotionUpdate request) {
        var actor = this.authorization.requireManager(authorization);
        var updated = promotions.update(id, request.values(), request.updatedAt());
        audits.record(actor, AUDIT_SITE, "promotion.update", "promotion", id.toString(), null);
        return updated;
    }

    @DeleteMapping("/promotions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePromotion(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        var actor = this.authorization.requireManager(authorization);
        promotions.delete(id);
        audits.record(actor, AUDIT_SITE, "promotion.delete", "promotion", id.toString(), null);
    }

    @GetMapping("/articles")
    public PagedModel<ArticleResponse> listArticles(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        this.authorization.requireManager(authorization);
        return articles.list(page, size, search, sort);
    }

    @GetMapping("/articles/{id}")
    public ArticleResponse getArticle(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireManager(authorization);
        return articles.get(id);
    }

    @PostMapping("/articles")
    @ResponseStatus(HttpStatus.CREATED)
    public ArticleResponse createArticle(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody ArticleInput request) {
        var actor = this.authorization.requireManager(authorization);
        var created = articles.create(request);
        audits.record(actor, AUDIT_SITE, "article.create", "article", created.id(), null);
        return created;
    }

    @PutMapping("/articles/{id}")
    public ArticleResponse updateArticle(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody ArticleUpdate request) {
        var actor = this.authorization.requireManager(authorization);
        var updated = articles.update(id, request.values(), request.updatedAt());
        audits.record(actor, AUDIT_SITE, "article.update", "article", id.toString(), null);
        return updated;
    }

    @DeleteMapping("/articles/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteArticle(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        var actor = this.authorization.requireManager(authorization);
        articles.delete(id);
        audits.record(actor, AUDIT_SITE, "article.delete", "article", id.toString(), null);
    }

    @GetMapping("/article-images")
    public PagedModel<ArticleImageResponse> listArticleImages(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String articleId,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        this.authorization.requireManager(authorization);
        return articleImages.list(articleId, page, size, search, sort);
    }

    @GetMapping("/article-images/{articleId}/{imageId}")
    public ArticleImageResponse getArticleImage(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID articleId,
            @PathVariable UUID imageId) {
        this.authorization.requireManager(authorization);
        return articleImages.get(articleId, imageId);
    }

    @PostMapping("/article-images")
    @ResponseStatus(HttpStatus.CREATED)
    public ArticleImageResponse createArticleImage(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody ArticleImageInput request) {
        var actor = this.authorization.requireManager(authorization);
        var created = articleImages.create(request);
        audits.record(actor, AUDIT_SITE, "article-image.create", "article-image",
                composite(created.articleId(), created.imageId()), null);
        return created;
    }

    @PutMapping("/article-images/{articleId}/{imageId}")
    public ArticleImageResponse updateArticleImage(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID articleId,
            @PathVariable UUID imageId,
            @Valid @RequestBody ArticleImageUpdate request) {
        var actor = this.authorization.requireManager(authorization);
        var updated = articleImages.update(articleId, imageId, request.values(), request.updatedAt());
        audits.record(actor, AUDIT_SITE, "article-image.update", "article-image",
                composite(articleId, imageId), null);
        return updated;
    }

    @DeleteMapping("/article-images/{articleId}/{imageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteArticleImage(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID articleId,
            @PathVariable UUID imageId) {
        var actor = this.authorization.requireManager(authorization);
        articleImages.delete(articleId, imageId);
        audits.record(actor, AUDIT_SITE, "article-image.delete", "article-image",
                composite(articleId, imageId), null);
    }

    @GetMapping("/products")
    public PagedModel<ProductResponse> listProducts(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        this.authorization.requireManager(authorization);
        return products.list(page, size, search, sort);
    }

    @GetMapping("/products/{id}")
    public ProductResponse getProduct(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireManager(authorization);
        return products.get(id);
    }

    @PostMapping("/products")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse createProduct(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody ProductInput request) {
        var actor = this.authorization.requireManager(authorization);
        var created = products.create(request);
        audits.record(actor, AUDIT_SITE, "product.create", "product", created.id(), null);
        return created;
    }

    @PutMapping("/products/{id}")
    public ProductResponse updateProduct(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody ProductUpdate request) {
        var actor = this.authorization.requireManager(authorization);
        var updated = products.update(id, request.values(), request.updatedAt());
        audits.record(actor, AUDIT_SITE, "product.update", "product", id.toString(), null);
        return updated;
    }

    @PostMapping("/products/{id}/archive")
    public ProductResponse archiveProduct(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody ArchiveRequest request) {
        var actor = this.authorization.requireManager(authorization);
        var archived = products.archive(id, request.updatedAt(), actor.name());
        audits.record(actor, AUDIT_SITE, "product.archive", "product", id.toString(), null);
        return archived;
    }

    @DeleteMapping("/products/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProduct(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        var actor = this.authorization.requireManager(authorization);
        products.delete(id);
        audits.record(actor, AUDIT_SITE, "product.delete", "product", id.toString(), null);
    }

    @GetMapping("/product-variants")
    public PagedModel<ProductVariantResponse> listProductVariants(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String productId,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        this.authorization.requireManager(authorization);
        return productVariants.list(productId, page, size, search, sort);
    }

    @GetMapping("/product-variants/{id}")
    public ProductVariantResponse getProductVariant(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireManager(authorization);
        return productVariants.get(id);
    }

    @PostMapping("/product-variants")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductVariantResponse createProductVariant(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody ProductVariantInput request) {
        var actor = this.authorization.requireManager(authorization);
        var created = productVariants.create(request);
        audits.record(actor, AUDIT_SITE, "product-variant.create", "product-variant", created.id(), null);
        return created;
    }

    @PutMapping("/product-variants/{id}")
    public ProductVariantResponse updateProductVariant(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody ProductVariantUpdate request) {
        var actor = this.authorization.requireManager(authorization);
        var updated = productVariants.update(id, request.values(), request.updatedAt());
        audits.record(actor, AUDIT_SITE, "product-variant.update", "product-variant", id.toString(), null);
        return updated;
    }

    @PostMapping("/product-variants/{id}/archive")
    public ProductVariantResponse archiveProductVariant(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody ArchiveRequest request) {
        var actor = this.authorization.requireManager(authorization);
        var archived = productVariants.archive(id, request.updatedAt(), actor.name());
        audits.record(actor, AUDIT_SITE, "product-variant.archive", "product-variant", id.toString(), null);
        return archived;
    }

    @DeleteMapping("/product-variants/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProductVariant(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        var actor = this.authorization.requireManager(authorization);
        productVariants.delete(id);
        audits.record(actor, AUDIT_SITE, "product-variant.delete", "product-variant", id.toString(), null);
    }

    @GetMapping("/product-reservations")
    public PagedModel<ProductReservationResponse> listProductReservations(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String productId,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        this.authorization.requireManager(authorization);
        return productReservations.list(productId, page, size, search, sort);
    }

    @GetMapping("/product-reservations/{id}")
    public ProductReservationResponse getProductReservation(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireManager(authorization);
        return productReservations.get(id);
    }

    @PutMapping("/product-reservations/{id}")
    public ProductReservationResponse updateProductReservation(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody ReservationUpdate request) {
        var actor = this.authorization.requireManager(authorization);
        var updated = productReservations.updateStatus(id, request.values(), request.updatedAt());
        audits.record(actor, AUDIT_SITE, "reservation.update", "product-reservation", id.toString(),
                updated.status());
        return updated;
    }

    @PostMapping("/product-reservations/{id}/cancel")
    public ProductReservationResponse cancelProductReservation(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody ReservationCancelRequest request) {
        var actor = this.authorization.requireManager(authorization);
        var cancelled = productReservations.cancel(id, request, actor.name());
        audits.record(actor, AUDIT_SITE, "reservation.cancel", "product-reservation", id.toString(), null);
        return cancelled;
    }

    @DeleteMapping("/product-reservations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProductReservation(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        var actor = this.authorization.requireManager(authorization);
        productReservations.delete(id);
        audits.record(actor, AUDIT_SITE, "reservation.delete", "product-reservation", id.toString(), null);
    }

    @GetMapping("/inquiries")
    public PagedModel<InquiryResponse> listInquiries(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        this.authorization.requireManager(authorization);
        return inquiries.list(page, size, search, sort);
    }

    @GetMapping("/inquiries/{id}")
    public InquiryResponse getInquiry(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireManager(authorization);
        return inquiries.get(id);
    }

    @PutMapping("/inquiries/{id}")
    public InquiryResponse updateInquiry(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody InquiryUpdate request) {
        var actor = this.authorization.requireManager(authorization);
        var updated = inquiries.update(id, request.values(), request.updatedAt());
        audits.record(actor, AUDIT_SITE, "inquiry.update", "inquiry", id.toString(), updated.status());
        return updated;
    }

    @DeleteMapping("/inquiries/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteInquiry(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        var actor = this.authorization.requireManager(authorization);
        inquiries.delete(id);
        audits.record(actor, AUDIT_SITE, "inquiry.delete", "inquiry", id.toString(), null);
    }

    private static String composite(Object first, Object second) {
        return first + "/" + second;
    }
}
