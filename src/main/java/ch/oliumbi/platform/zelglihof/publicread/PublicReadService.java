package ch.oliumbi.platform.zelglihof.publicread;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.assets.api.ImageSummary;
import ch.oliumbi.platform.shared.studio.StudioSupport;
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
        var slice = slice(rows, page, pageSize);
        var variantsByProduct = repository.variants(
                slice.items().stream().map(PublicReadRepository.ProductRow::id).toList());
        var imageIds = collectProductImageIds(slice.items(), variantsByProduct);
        var images = assets.publicImages(imageIds);
        return new PageResponse<>(
                slice.items().stream()
                        .map(product ->
                                product(product, variantsByProduct.getOrDefault(product.id(), List.of()), images))
                        .toList(),
                slice.nextPage());
    }

    @Transactional(readOnly = true)
    public ProductResponse product(UUID productId) {
        var product = repository.product(productId);
        if (product == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "resource.not_found", "Product not found");
        }
        var variants = repository.variants(List.of(product.id())).getOrDefault(product.id(), List.of());
        var imageIds = collectProductImageIds(List.of(product), Map.of(product.id(), variants));
        return product(product, variants, assets.publicImages(imageIds));
    }

    @Transactional(readOnly = true)
    public PageResponse<PromotionSummary> promotions(int page, Integer size) {
        var pageSize = pageSize(size);
        validatePage(page);
        var slice = slice(repository.promotions(page, pageSize), page, pageSize);
        var images = assets.publicImages(slice.items().stream()
                .map(PublicReadRepository.PromotionRow::imageId)
                .toList());
        return new PageResponse<>(
                slice.items().stream()
                        .map(promotion -> new PromotionSummary(
                                promotion.id(),
                                promotion.title(),
                                promotion.description(),
                                promotion.link(),
                                promotion.startsAt(),
                                promotion.endsAt(),
                                assets.find(images, promotion.imageId())))
                        .toList(),
                slice.nextPage());
    }

    @Transactional(readOnly = true)
    public PageResponse<ArticleSummary> articles(int page, Integer size) {
        var pageSize = pageSize(size);
        validatePage(page);
        var slice = slice(repository.articles(page, pageSize), page, pageSize);
        var images = assets.publicImages(slice.items().stream()
                .map(PublicReadRepository.ArticleRow::imageId)
                .toList());
        return new PageResponse<>(
                slice.items().stream()
                        .map(article -> new ArticleSummary(
                                article.id(),
                                article.slug(),
                                article.title(),
                                article.description(),
                                article.publishedOn(),
                                assets.find(images, article.imageId())))
                        .toList(),
                slice.nextPage());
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

    private static List<UUID> collectProductImageIds(
            List<PublicReadRepository.ProductRow> products,
            Map<UUID, List<PublicReadRepository.VariantRow>> variantsByProduct) {
        var imageIds = new ArrayList<UUID>();
        for (var product : products) {
            imageIds.add(product.imageId());
            variantsByProduct.getOrDefault(product.id(), List.of()).forEach(variant -> imageIds.add(variant.imageId()));
        }
        return imageIds;
    }

    private ProductResponse product(
            PublicReadRepository.ProductRow product,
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
        var stock = variantRows.stream()
                .map(PublicReadRepository.VariantRow::quantity)
                .toArray(Integer[]::new);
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

    static int pageSize(Integer size) {
        if (size == null) {
            return StudioSupport.DEFAULT_PAGE_SIZE;
        }
        if (size < 1 || size > StudioSupport.MAX_PAGE_SIZE) {
            throw StudioSupport.validation("size must be between 1 and " + StudioSupport.MAX_PAGE_SIZE);
        }
        return size;
    }

    static void validatePage(int page) {
        if (page < 0) {
            throw StudioSupport.validation("page must not be negative");
        }
    }

    static <T> Slice<T> slice(List<T> rows, int page, int size) {
        var nextPage = hasNext(rows.size(), size) ? page + 1 : null;
        return new Slice<>(rows.subList(0, Math.min(rows.size(), size)), nextPage);
    }

    static boolean hasNext(int rowCount, int size) {
        return rowCount > size;
    }

    record Slice<T>(List<T> items, Integer nextPage) {}
}
