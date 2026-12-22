package ch.oliumbi.platform.zelglihof.promotions;

import ch.oliumbi.platform.zelglihof.publicread.PageResponse;
import ch.oliumbi.platform.zelglihof.publicread.PromotionSummary;
import ch.oliumbi.platform.zelglihof.publicread.PublicReadService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController("zelglihofPromotionsController")
@RequestMapping("/api/v1/public/zelglihof")
public class PromotionsController {

    private final PublicReadService reads;

    public PromotionsController(PublicReadService reads) {
        this.reads = reads;
    }

    @GetMapping("/promotions")
    public PageResponse<PromotionSummary> promotions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(required = false) Integer size) {
        return reads.promotions(page, size);
    }
}
