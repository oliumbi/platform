package ch.oliumbi.platform.unclet.web;

import ch.oliumbi.platform.unclet.reviews.ReviewsResponse;
import ch.oliumbi.platform.unclet.reviews.ReviewsService;
import ch.oliumbi.platform.unclet.showcases.ShowcaseDetail;
import ch.oliumbi.platform.unclet.showcases.ShowcasesResponse;
import ch.oliumbi.platform.unclet.showcases.ShowcasesService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/unclet")
public class UncleTController {

    private final ShowcasesService showcases;
    private final ReviewsService reviews;

    public UncleTController(ShowcasesService showcases, ReviewsService reviews) {
        this.showcases = showcases;
        this.reviews = reviews;
    }

    @GetMapping("/showcases")
    public ShowcasesResponse showcases(@RequestParam(defaultValue = "0") int page) {
        return showcases.page(page);
    }

    @GetMapping("/showcases/{slug}")
    public ShowcaseDetail showcase(@PathVariable String slug) {
        return showcases.detail(slug);
    }

    @GetMapping("/reviews")
    public ReviewsResponse reviews(@RequestParam(defaultValue = "0") int page) {
        return reviews.page(page);
    }
}
