package ch.oliumbi.platform.zelglihof;

import ch.oliumbi.platform.zelglihof.ArticleAdminModels.ArticleInput;
import ch.oliumbi.platform.zelglihof.ArticleAdminModels.ArticleResponse;
import ch.oliumbi.platform.zelglihof.ArticleAdminModels.ArticleUpdate;
import ch.oliumbi.platform.zelglihof.ArticleImageAdminModels.ArticleImageInput;
import ch.oliumbi.platform.zelglihof.ArticleImageAdminModels.ArticleImageResponse;
import ch.oliumbi.platform.zelglihof.ArticleImageAdminModels.ArticleImageUpdate;
import ch.oliumbi.platform.zelglihof.InquiryAdminModels.InquiryResponse;
import ch.oliumbi.platform.zelglihof.InquiryAdminModels.InquiryUpdate;
import ch.oliumbi.platform.zelglihof.ProductAdminModels.ProductInput;
import ch.oliumbi.platform.zelglihof.ProductAdminModels.ProductResponse;
import ch.oliumbi.platform.zelglihof.ProductAdminModels.ProductUpdate;
import ch.oliumbi.platform.zelglihof.ProductReservationAdminModels.ProductReservationResponse;
import ch.oliumbi.platform.zelglihof.ProductReservationAdminModels.ReservationCancelRequest;
import ch.oliumbi.platform.zelglihof.ProductReservationAdminModels.ReservationUpdate;
import ch.oliumbi.platform.zelglihof.ProductVariantAdminModels.ProductVariantInput;
import ch.oliumbi.platform.zelglihof.ProductVariantAdminModels.ProductVariantResponse;
import ch.oliumbi.platform.zelglihof.ProductVariantAdminModels.ProductVariantUpdate;
import ch.oliumbi.platform.zelglihof.PromotionAdminModels.PromotionInput;
import ch.oliumbi.platform.zelglihof.PromotionAdminModels.PromotionResponse;
import ch.oliumbi.platform.zelglihof.PromotionAdminModels.PromotionUpdate;
import jakarta.validation.Valid;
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

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/zelglihof")
public class ZelglihofAdminController {

    private final ZelglihofPromotionAdminService promotions;
    private final ArticleAdminService articles;
    private final ArticleImageAdminService articleImages;
    private final ProductAdminService products;
    private final ProductVariantAdminService productVariants;
    private final ProductReservationAdminService productReservations;
    private final ZelglihofInquiryAdminService inquiries;
    private final ZelglihofAuthorization authorization;

    public ZelglihofAdminController(ZelglihofPromotionAdminService promotions,
                                    ArticleAdminService articles,
                                    ArticleImageAdminService articleImages,
                                    ProductAdminService products,
                                    ProductVariantAdminService productVariants,
                                    ProductReservationAdminService productReservations,
                                    ZelglihofInquiryAdminService inquiries,
                                    ZelglihofAuthorization authorization) {
        this.promotions = promotions;
        this.articles = articles;
        this.articleImages = articleImages;
        this.products = products;
        this.productVariants = productVariants;
        this.productReservations = productReservations;
        this.inquiries = inquiries;
        this.authorization = authorization;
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
        this.authorization.requireManager(authorization);
        return promotions.create(request);
    }

    @PutMapping("/promotions/{id}")
    public PromotionResponse updatePromotion(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody PromotionUpdate request) {
        this.authorization.requireManager(authorization);
        return promotions.update(id, request.values(), request.updatedAt());
    }

    @DeleteMapping("/promotions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePromotion(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireManager(authorization);
        promotions.delete(id);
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
        this.authorization.requireManager(authorization);
        return articles.create(request);
    }

    @PutMapping("/articles/{id}")
    public ArticleResponse updateArticle(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody ArticleUpdate request) {
        this.authorization.requireManager(authorization);
        return articles.update(id, request.values(), request.updatedAt());
    }

    @DeleteMapping("/articles/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteArticle(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireManager(authorization);
        articles.delete(id);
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
        this.authorization.requireManager(authorization);
        return articleImages.create(request);
    }

    @PutMapping("/article-images/{articleId}/{imageId}")
    public ArticleImageResponse updateArticleImage(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID articleId,
            @PathVariable UUID imageId,
            @Valid @RequestBody ArticleImageUpdate request) {
        this.authorization.requireManager(authorization);
        return articleImages.update(articleId, imageId, request.values(), request.updatedAt());
    }

    @DeleteMapping("/article-images/{articleId}/{imageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteArticleImage(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID articleId,
            @PathVariable UUID imageId) {
        this.authorization.requireManager(authorization);
        articleImages.delete(articleId, imageId);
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
        this.authorization.requireManager(authorization);
        return products.create(request);
    }

    @PutMapping("/products/{id}")
    public ProductResponse updateProduct(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody ProductUpdate request) {
        this.authorization.requireManager(authorization);
        return products.update(id, request.values(), request.updatedAt());
    }

    @PostMapping("/products/{id}/archive")
    public ProductResponse archiveProduct(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody ArchiveRequest request) {
        var actor = this.authorization.requireManager(authorization);
        return products.archive(id, request.updatedAt(), actor.name());
    }

    @DeleteMapping("/products/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProduct(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireManager(authorization);
        products.delete(id);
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
        this.authorization.requireManager(authorization);
        return productVariants.create(request);
    }

    @PutMapping("/product-variants/{id}")
    public ProductVariantResponse updateProductVariant(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody ProductVariantUpdate request) {
        this.authorization.requireManager(authorization);
        return productVariants.update(id, request.values(), request.updatedAt());
    }

    @PostMapping("/product-variants/{id}/archive")
    public ProductVariantResponse archiveProductVariant(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody ArchiveRequest request) {
        var actor = this.authorization.requireManager(authorization);
        return productVariants.archive(id, request.updatedAt(), actor.name());
    }

    @DeleteMapping("/product-variants/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProductVariant(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireManager(authorization);
        productVariants.delete(id);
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
        this.authorization.requireManager(authorization);
        return productReservations.updateStatus(id, request.values(), request.updatedAt());
    }

    @PostMapping("/product-reservations/{id}/cancel")
    public ProductReservationResponse cancelProductReservation(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody ReservationCancelRequest request) {
        var actor = this.authorization.requireManager(authorization);
        return productReservations.cancel(id, request, actor.name());
    }

    @DeleteMapping("/product-reservations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProductReservation(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireManager(authorization);
        productReservations.delete(id);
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
        this.authorization.requireManager(authorization);
        return inquiries.update(id, request.values(), request.updatedAt());
    }

    @DeleteMapping("/inquiries/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteInquiry(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireManager(authorization);
        inquiries.delete(id);
    }
}
