package ch.oliumbi.platform.zelglihof.articles;

import ch.oliumbi.platform.zelglihof.publicread.ArticleDetail;
import ch.oliumbi.platform.zelglihof.publicread.ArticleSummary;
import ch.oliumbi.platform.zelglihof.publicread.PageResponse;
import ch.oliumbi.platform.zelglihof.publicread.PublicReadService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController("zelglihofArticlesController")
@RequestMapping("/api/v1/public/zelglihof")
public class ArticlesController {

    private final PublicReadService reads;

    public ArticlesController(PublicReadService reads) {
        this.reads = reads;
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
