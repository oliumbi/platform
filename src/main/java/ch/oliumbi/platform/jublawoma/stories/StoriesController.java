package ch.oliumbi.platform.jublawoma.stories;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/jublawoma")
public class StoriesController {

    private final StoriesService stories;

    public StoriesController(StoriesService stories) {
        this.stories = stories;
    }

    @GetMapping("/stories")
    public StoriesResponse stories(@RequestParam(defaultValue = "0") int page) {
        return stories.page(page);
    }

    @GetMapping("/stories/{slug}")
    public StoryDetail story(@PathVariable String slug) {
        return stories.detail(slug);
    }
}
