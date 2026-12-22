package ch.oliumbi.platform.unclet.admin;

import ch.oliumbi.platform.identity.api.AuditRecorder;
import ch.oliumbi.platform.unclet.inquiries.InquiryAdminService;
import ch.oliumbi.platform.unclet.inquiries.InquiryModels.InquiryResponse;
import ch.oliumbi.platform.unclet.inquiries.InquiryModels.InquiryUpdate;
import ch.oliumbi.platform.unclet.reviews.ReviewAdminService;
import ch.oliumbi.platform.unclet.reviews.ReviewModels.ReviewInput;
import ch.oliumbi.platform.unclet.reviews.ReviewModels.ReviewResponse;
import ch.oliumbi.platform.unclet.reviews.ReviewModels.ReviewUpdate;
import ch.oliumbi.platform.unclet.showcases.ShowcaseAdminService;
import ch.oliumbi.platform.unclet.showcases.ShowcaseImageAdminService;
import ch.oliumbi.platform.unclet.showcases.ShowcaseImageModels.ShowcaseImageInput;
import ch.oliumbi.platform.unclet.showcases.ShowcaseImageModels.ShowcaseImageResponse;
import ch.oliumbi.platform.unclet.showcases.ShowcaseImageModels.ShowcaseImageUpdate;
import ch.oliumbi.platform.unclet.showcases.ShowcaseModels.ShowcaseInput;
import ch.oliumbi.platform.unclet.showcases.ShowcaseModels.ShowcaseResponse;
import ch.oliumbi.platform.unclet.showcases.ShowcaseModels.ShowcaseUpdate;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/unclet")
public class UncletAdminController {

    private static final String AUDIT_SITE = "unclet";

    private final ShowcaseAdminService showcases;
    private final ShowcaseImageAdminService showcaseImages;
    private final ReviewAdminService reviews;
    private final InquiryAdminService inquiries;
    private final AuditRecorder audits;

    public UncletAdminController(ShowcaseAdminService showcases,
                                 ShowcaseImageAdminService showcaseImages,
                                 ReviewAdminService reviews,
                                 InquiryAdminService inquiries,
                                 AuditRecorder audits) {
        this.showcases = showcases;
        this.showcaseImages = showcaseImages;
        this.reviews = reviews;
        this.inquiries = inquiries;
        this.audits = audits;
    }

    @GetMapping("/showcases")
    public PagedModel<ShowcaseResponse> listShowcases(
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        return showcases.list(page, size, search, sort);
    }

    @GetMapping("/showcases/{id}")
    public ShowcaseResponse getShowcase(@PathVariable UUID id) {
        return showcases.get(id);
    }

    @PostMapping("/showcases")
    @ResponseStatus(HttpStatus.CREATED)
    public ShowcaseResponse createShowcase(HttpServletRequest request, @Valid @RequestBody ShowcaseInput body) {
        var created = showcases.create(body);
        audit(request, "showcase.create", "showcase", created.id(), null);
        return created;
    }

    @PutMapping("/showcases/{id}")
    public ShowcaseResponse updateShowcase(HttpServletRequest request, @PathVariable UUID id,
                                           @Valid @RequestBody ShowcaseUpdate body) {
        var updated = showcases.update(id, body.values(), body.updatedAt());
        audit(request, "showcase.update", "showcase", id.toString(), null);
        return updated;
    }

    @DeleteMapping("/showcases/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteShowcase(HttpServletRequest request, @PathVariable UUID id) {
        showcases.delete(id);
        audit(request, "showcase.delete", "showcase", id.toString(), null);
    }

    @GetMapping("/showcase-images")
    public PagedModel<ShowcaseImageResponse> listShowcaseImages(
            @RequestParam(required = false) String showcaseId,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        return showcaseImages.list(showcaseId, page, size, search, sort);
    }

    @GetMapping("/showcase-images/{showcaseId}/{imageId}")
    public ShowcaseImageResponse getShowcaseImage(@PathVariable UUID showcaseId, @PathVariable UUID imageId) {
        return showcaseImages.get(showcaseId, imageId);
    }

    @PostMapping("/showcase-images")
    @ResponseStatus(HttpStatus.CREATED)
    public ShowcaseImageResponse createShowcaseImage(HttpServletRequest request,
                                                     @Valid @RequestBody ShowcaseImageInput body) {
        var created = showcaseImages.create(body);
        audit(request, "showcase-image.create", "showcase-image",
                composite(created.showcaseId(), created.imageId()), null);
        return created;
    }

    @PutMapping("/showcase-images/{showcaseId}/{imageId}")
    public ShowcaseImageResponse updateShowcaseImage(HttpServletRequest request, @PathVariable UUID showcaseId,
                                                     @PathVariable UUID imageId,
                                                     @Valid @RequestBody ShowcaseImageUpdate body) {
        var updated = showcaseImages.update(showcaseId, imageId, body.values(), body.updatedAt());
        audit(request, "showcase-image.update", "showcase-image", composite(showcaseId, imageId), null);
        return updated;
    }

    @DeleteMapping("/showcase-images/{showcaseId}/{imageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteShowcaseImage(HttpServletRequest request, @PathVariable UUID showcaseId,
                                    @PathVariable UUID imageId) {
        showcaseImages.delete(showcaseId, imageId);
        audit(request, "showcase-image.delete", "showcase-image", composite(showcaseId, imageId), null);
    }

    @GetMapping("/reviews")
    public PagedModel<ReviewResponse> listReviews(
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        return reviews.list(page, size, search, sort);
    }

    @GetMapping("/reviews/{id}")
    public ReviewResponse getReview(@PathVariable UUID id) {
        return reviews.get(id);
    }

    @PostMapping("/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewResponse createReview(HttpServletRequest request, @Valid @RequestBody ReviewInput body) {
        var created = reviews.create(body);
        audit(request, "review.create", "review", created.id(), null);
        return created;
    }

    @PutMapping("/reviews/{id}")
    public ReviewResponse updateReview(HttpServletRequest request, @PathVariable UUID id,
                                       @Valid @RequestBody ReviewUpdate body) {
        var updated = reviews.update(id, body.values(), body.updatedAt());
        audit(request, "review.update", "review", id.toString(), updated.visible() ? "public" : "hidden");
        return updated;
    }

    @DeleteMapping("/reviews/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteReview(HttpServletRequest request, @PathVariable UUID id) {
        reviews.delete(id);
        audit(request, "review.delete", "review", id.toString(), null);
    }

    @GetMapping("/inquiries")
    public PagedModel<InquiryResponse> listInquiries(
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        return inquiries.list(page, size, search, sort);
    }

    @GetMapping("/inquiries/{id}")
    public InquiryResponse getInquiry(@PathVariable UUID id) {
        return inquiries.get(id);
    }

    @PutMapping("/inquiries/{id}")
    public InquiryResponse updateInquiry(HttpServletRequest request, @PathVariable UUID id,
                                         @Valid @RequestBody InquiryUpdate body) {
        var updated = inquiries.update(id, body.values(), body.updatedAt());
        audit(request, "inquiry.update", "inquiry", id.toString(), updated.status());
        return updated;
    }

    @DeleteMapping("/inquiries/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteInquiry(HttpServletRequest request, @PathVariable UUID id) {
        inquiries.delete(id);
        audit(request, "inquiry.delete", "inquiry", id.toString(), null);
    }

    private void audit(HttpServletRequest request, String action, String entity, String entityId, String summary) {
        audits.record(UncletAdminAuthorization.requireActor(request), AUDIT_SITE, action, entity, entityId, summary);
    }

    private static String composite(Object first, Object second) {
        return first + "/" + second;
    }
}
