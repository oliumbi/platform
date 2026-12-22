package ch.oliumbi.platform.zelglihof.products;

import ch.oliumbi.platform.zelglihof.publicread.PageResponse;
import ch.oliumbi.platform.zelglihof.publicread.ProductResponse;
import ch.oliumbi.platform.zelglihof.publicread.PublicReadService;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController("zelglihofProductsController")
@RequestMapping("/api/v1/public/zelglihof")
public class ProductsController {

    private final PublicReadService reads;

    public ProductsController(PublicReadService reads) {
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
}
