package ch.oliumbi.platform.zelglihof.publicread;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.assets.api.ImageSummary;
import ch.oliumbi.platform.shared.web.ApiException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PublicReadService {

    static final int DEFAULT_PAGE_SIZE = 30;
    private static final int MAX_PAGE_SIZE = 100;

    private final PublicReadRepository repository;
    private final AssetsService assets;

    public PublicReadService(PublicReadRepository repository, AssetsService assets) {
        this.repository = repository;
        this.assets = assets;
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> products(int page, Integer size) {
        var pageSize = pageSize(size);
        validatePage(page);
        var rows = repository.products(page, pageSize);
        var nextPage = hasNext(rows.size(), page, pageSize) ? page + 1 : null;
        var items = rows.subList(0, Math.min(rows.size(), pageSize));
        var variantsByProduct = repository.variants(items.stream().map(PublicReadRepository.ProductRow::id).toList());
        var imageIds = new ArrayList<UUID>();
        for (var product : items) {
            imageIds.add(product.imageId());
            variantsByProduct.getOrDefault(product.id(), List.of()).forEach(variant -> imageIds.add(variant.imageId()));
        }
        var images = assets.publicImages(imageIds);
        return new PageResponse<>(items.stream()
                .map(product -> product(product, variantsByProduct.getOrDefault(product.id(), List.of()), images))
                .toList(), nextPage);
    }

    @Transactional(readOnly = true)
    public ProductResponse product(UUID productId) {
        var product = repository.product(productId);
        if (product == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "resource.not_found", "Product not found");
        }
        var variants = repository.variants(List.of(product.id())).getOrDefault(product.id(), List.of());
        var imageIds = new ArrayList<UUID>();
        imageIds.add(product.imageId());
        variants.forEach(variant -> imageIds.add(variant.imageId()));
        return product(product, variants, assets.publicImages(imageIds));
    }

    @Transactional(readOnly = true)
    public PageResponse<PromotionSummary> promotions(int page, Integer size) {
        var pageSize = pageSize(size);
        validatePage(page);
        var rows = repository.promotions(page, pageSize);
        var nextPage = hasNext(rows.size(), page, pageSize) ? page + 1 : null;
        var items = rows.subList(0, Math.min(rows.size(), pageSize));
        var images = assets.publicImages(items.stream().map(PublicReadRepository.PromotionRow::imageId).toList());
        return new PageResponse<>(items.stream()
                .map(promotion -> new PromotionSummary(
                        promotion.id(),
                        promotion.title(),
                        promotion.description(),
                        promotion.link(),
                        promotion.startsAt(),
                        promotion.endsAt(),
                        assets.find(images, promotion.imageId())))
                .toList(), nextPage);
    }

    @Transactional(readOnly = true)
    public PageResponse<ArticleSummary> articles(int page, Integer size) {
        var pageSize = pageSize(size);
        validatePage(page);
        var rows = repository.articles(page, pageSize);
        var nextPage = hasNext(rows.size(), page, pageSize) ? page + 1 : null;
        var items = rows.subList(0, Math.min(rows.size(), pageSize));
        var images = assets.publicImages(items.stream().map(PublicReadRepository.ArticleRow::imageId).toList());
        return new PageResponse<>(items.stream()
                .map(article -> new ArticleSummary(
                        article.id(),
                        article.slug(),
                        article.title(),
                        article.description(),
                        article.publishedOn(),
                        assets.find(images, article.imageId())))
                .toList(), nextPage);
    }

    @Transactional(readOnly = true)
    public ArticleDetail article(String slug) {
        var article = repository.article(slug);
        if (article == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "resource.not_found", "Article not found");
        }
        var attachments = repository.articleImages(article.id());
        var imageIds = new ArrayList<UUID>();
        imageIds.add(article.imageId());
        attachments.forEach(attachment -> imageIds.add(attachment.imageId()));
        var images = assets.publicImages(imageIds);
        // Gallery entries keep their own description and hide non-public images,
        // mirroring the public article detail contract.
        var gallery = attachments.stream()
                .filter(attachment -> images.containsKey(attachment.imageId()))
                .map(attachment -> new ArticleGalleryItem(attachment.imageId(), attachment.description()))
                .toList();
        return new ArticleDetail(
                article.id(),
                article.slug(),
                article.title(),
                article.description(),
                article.publishedOn(),
                assets.find(images, article.imageId()),
                article.body(),
                gallery);
    }

    private ProductResponse product(PublicReadRepository.ProductRow product,
                                    List<PublicReadRepository.VariantRow> variantRows,
                                    Map<UUID, ImageSummary> images) {
        var variants = variantRows.stream()
                .map(variant -> new VariantResponse(
                        variant.id(),
                        variant.productId(),
                        variant.name(),
                        variant.description(),
                        variant.price(),
                        variant.quantity(),
                        variant.createdAt(),
                        variant.updatedAt(),
                        assets.find(images, variant.imageId()),
                        AvailabilityPolicy.variantStock(variant.quantity())))
                .toList();
        var stock = variantRows.stream().map(PublicReadRepository.VariantRow::quantity).toArray(Integer[]::new);
        var availability = AvailabilityPolicy.productAvailability(product.reservable(), product.windowOpen(), stock);
        return new ProductResponse(
                product.id(),
                product.name(),
                product.description(),
                product.body(),
                product.visible(),
                product.reservable(),
                product.startsAt(),
                product.endsAt(),
                product.createdAt(),
                product.updatedAt(),
                assets.find(images, product.imageId()),
                availability,
                variants);
    }

    private static int pageSize(Integer size) {
        if (size == null) {
            return DEFAULT_PAGE_SIZE;
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation.failed",
                    "size must be between 1 and " + MAX_PAGE_SIZE);
        }
        return size;
    }

    private static void validatePage(int page) {
        if (page < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", "page must not be negative");
        }
    }

    private static boolean hasNext(int rowCount, int page, int size) {
        return rowCount > size;
    }
}
