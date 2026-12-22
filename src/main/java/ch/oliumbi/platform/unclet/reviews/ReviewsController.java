package ch.oliumbi.platform.unclet.reviews;

import ch.oliumbi.platform.unclet.service.UncletSubmissionService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController("uncletReviewsController")
@RequestMapping("/api/v1/public/unclet/reviews")
public class ReviewsController {

    private final ReviewsService reviews;
    private final UncletSubmissionService submissions;

    public ReviewsController(ReviewsService reviews, UncletSubmissionService submissions) {
        this.reviews = reviews;
        this.submissions = submissions;
    }

    @GetMapping
    public ReviewsResponse list(@RequestParam(defaultValue = "0") int page) {
        return reviews.page(page);
    }

    @PostMapping
    public ReviewSubmissionResponse submit(@Valid @RequestBody ReviewSubmissionRequest request) {
        return submissions.submitReview(request);
    }
}
