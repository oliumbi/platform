package ch.oliumbi.platform.unclet.api;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/unclet")
public class UncleTSubmissionController {

    private final UncletSubmissionService submissions;

    public UncleTSubmissionController(UncletSubmissionService submissions) {
        this.submissions = submissions;
    }

    @PostMapping("/inquiries")
    public InquirySubmissionResponse inquiry(@Valid @RequestBody InquirySubmissionRequest request) {
        return submissions.submitInquiry(request);
    }

    @PostMapping("/reviews")
    public ReviewSubmissionResponse review(@Valid @RequestBody ReviewSubmissionRequest request) {
        return submissions.submitReview(request);
    }
}
