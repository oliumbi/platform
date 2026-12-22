package ch.oliumbi.platform.zelglihof.inquiries;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/zelglihof")
public class InquiryController {

    private final InquiryService inquiries;

    public InquiryController(InquiryService inquiries) {
        this.inquiries = inquiries;
    }

    @PostMapping("/inquiries")
    public InquiryResponse submit(@Valid @RequestBody InquiryRequest request) {
        return inquiries.submit(request);
    }
}
