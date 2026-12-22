package ch.oliumbi.platform.unclet.inquiries;

import ch.oliumbi.platform.unclet.service.UncletSubmissionService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController("uncletInquiriesController")
@RequestMapping("/api/v1/public/unclet/inquiries")
public class InquiriesController {

    private final UncletSubmissionService submissions;

    public InquiriesController(UncletSubmissionService submissions) {
        this.submissions = submissions;
    }

    @PostMapping
    public InquirySubmissionResponse submit(@Valid @RequestBody InquirySubmissionRequest request) {
        return submissions.submitInquiry(request);
    }
}
