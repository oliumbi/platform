package ch.oliumbi.platform.unclet.showcases;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController("uncletShowcasesController")
@RequestMapping("/api/v1/public/unclet/showcases")
public class ShowcasesController {

    private final ShowcasesService showcases;

    public ShowcasesController(ShowcasesService showcases) {
        this.showcases = showcases;
    }

    @GetMapping
    public ShowcasesResponse list(@RequestParam(defaultValue = "0") int page) {
        return showcases.page(page);
    }

    @GetMapping("/{slug}")
    public ShowcaseDetail detail(@PathVariable String slug) {
        return showcases.detail(slug);
    }
}
