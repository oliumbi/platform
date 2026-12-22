package ch.oliumbi.platform.jublawoma.donations;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/jublawoma")
public class DonationsController {

    private final DonationsService donations;
    private final DonationCommitmentService commitments;

    public DonationsController(DonationsService donations, DonationCommitmentService commitments) {
        this.donations = donations;
        this.commitments = commitments;
    }

    @GetMapping("/donations")
    public DonationsResponse donations() {
        return donations.current();
    }

    @PostMapping("/donation-commitments")
    public DonationCommitmentResponse commit(@Valid @RequestBody DonationCommitmentRequest request) {
        return commitments.commit(request);
    }
}
