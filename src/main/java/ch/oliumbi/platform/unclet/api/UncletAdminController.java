package ch.oliumbi.platform.unclet.api;

import ch.oliumbi.platform.unclet.api.InquiryModels.InquiryResponse;
import ch.oliumbi.platform.unclet.api.InquiryModels.InquiryUpdate;
import ch.oliumbi.platform.unclet.api.ReviewModels.ReviewInput;
import ch.oliumbi.platform.unclet.api.ReviewModels.ReviewResponse;
import ch.oliumbi.platform.unclet.api.ReviewModels.ReviewUpdate;
import ch.oliumbi.platform.unclet.api.ShowcaseImageModels.ShowcaseImageInput;
import ch.oliumbi.platform.unclet.api.ShowcaseImageModels.ShowcaseImageResponse;
import ch.oliumbi.platform.unclet.api.ShowcaseImageModels.ShowcaseImageUpdate;
import ch.oliumbi.platform.unclet.api.ShowcaseModels.ShowcaseInput;
import ch.oliumbi.platform.unclet.api.ShowcaseModels.ShowcaseResponse;
import ch.oliumbi.platform.unclet.api.ShowcaseModels.ShowcaseUpdate;
import jakarta.validation.Valid;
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

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/unclet")
public class UncletAdminController {

    private final ShowcaseAdminService showcases;
    private final ShowcaseImageAdminService showcaseImages;
    private final ReviewAdminService reviews;
    private final InquiryAdminService inquiries;

    public UncletAdminController(ShowcaseAdminService showcases,
                                 ShowcaseImageAdminService showcaseImages,
                                 ReviewAdminService reviews,
                                 InquiryAdminService inquiries) {
        this.showcases = showcases;
        this.showcaseImages = showcaseImages;
        this.reviews = reviews;
        this.inquiries = inquiries;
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
    public ShowcaseResponse createShowcase(@Valid @RequestBody ShowcaseInput request) {
        return showcases.create(request);
    }

    @PutMapping("/showcases/{id}")
    public ShowcaseResponse updateShowcase(@PathVariable UUID id, @Valid @RequestBody ShowcaseUpdate request) {
        return showcases.update(id, request.values(), request.updatedAt());
    }

    @DeleteMapping("/showcases/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteShowcase(@PathVariable UUID id) {
        showcases.delete(id);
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
    public ShowcaseImageResponse createShowcaseImage(@Valid @RequestBody ShowcaseImageInput request) {
        return showcaseImages.create(request);
    }

    @PutMapping("/showcase-images/{showcaseId}/{imageId}")
    public ShowcaseImageResponse updateShowcaseImage(@PathVariable UUID showcaseId,
                                                     @PathVariable UUID imageId,
                                                     @Valid @RequestBody ShowcaseImageUpdate request) {
        return showcaseImages.update(showcaseId, imageId, request.values(), request.updatedAt());
    }

    @DeleteMapping("/showcase-images/{showcaseId}/{imageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteShowcaseImage(@PathVariable UUID showcaseId, @PathVariable UUID imageId) {
        showcaseImages.delete(showcaseId, imageId);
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
    public ReviewResponse createReview(@Valid @RequestBody ReviewInput request) {
        return reviews.create(request);
    }

    @PutMapping("/reviews/{id}")
    public ReviewResponse updateReview(@PathVariable UUID id, @Valid @RequestBody ReviewUpdate request) {
        return reviews.update(id, request.values(), request.updatedAt());
    }

    @DeleteMapping("/reviews/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteReview(@PathVariable UUID id) {
        reviews.delete(id);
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
    public InquiryResponse updateInquiry(@PathVariable UUID id, @Valid @RequestBody InquiryUpdate request) {
        return inquiries.update(id, request.values(), request.updatedAt());
    }

    @DeleteMapping("/inquiries/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteInquiry(@PathVariable UUID id) {
        inquiries.delete(id);
    }
}
