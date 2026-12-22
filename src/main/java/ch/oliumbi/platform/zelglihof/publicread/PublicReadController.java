package ch.oliumbi.platform.zelglihof.publicread;

import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/zelglihof")
public class PublicReadController {

    private final PublicReadService reads;

    public PublicReadController(PublicReadService reads) {
        this.reads = reads;
    }

    @GetMapping("/products")
    public PageResponse<ProductResponse> products(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(required = false) Integer size) {
        return reads.products(page, size);
    }

    @GetMapping("/products/{productId}")
    public ProductResponse product(@PathVariable UUID productId) {
        return reads.product(productId);
    }

    @GetMapping("/promotions")
    public PageResponse<PromotionSummary> promotions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(required = false) Integer size) {
        return reads.promotions(page, size);
    }

    @GetMapping("/latest")
    public PageResponse<ArticleSummary> latest(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(required = false) Integer size) {
        return reads.articles(page, size);
    }

    @GetMapping("/latest/{slug}")
    public ArticleDetail latestDetail(@PathVariable String slug) {
        return reads.article(slug);
    }
}
