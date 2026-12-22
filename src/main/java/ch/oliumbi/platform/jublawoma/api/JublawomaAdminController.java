package ch.oliumbi.platform.jublawoma.api;

import ch.oliumbi.platform.jublawoma.api.DonationCommitmentModels.DonationCommitmentResponse;
import ch.oliumbi.platform.jublawoma.api.DonationItemModels.DonationItemInput;
import ch.oliumbi.platform.jublawoma.api.DonationItemModels.DonationItemResponse;
import ch.oliumbi.platform.jublawoma.api.DonationItemModels.DonationItemUpdate;
import ch.oliumbi.platform.jublawoma.api.DonationModels.DonationInput;
import ch.oliumbi.platform.jublawoma.api.DonationModels.DonationResponse;
import ch.oliumbi.platform.jublawoma.api.DonationModels.DonationUpdate;
import ch.oliumbi.platform.jublawoma.api.EventModels.EventInput;
import ch.oliumbi.platform.jublawoma.api.EventModels.EventResponse;
import ch.oliumbi.platform.jublawoma.api.EventModels.EventUpdate;
import ch.oliumbi.platform.jublawoma.api.MemberModels.MemberInput;
import ch.oliumbi.platform.jublawoma.api.MemberModels.MemberResponse;
import ch.oliumbi.platform.jublawoma.api.MemberModels.MemberUpdate;
import ch.oliumbi.platform.jublawoma.api.PromotionModels.PromotionInput;
import ch.oliumbi.platform.jublawoma.api.PromotionModels.PromotionResponse;
import ch.oliumbi.platform.jublawoma.api.PromotionModels.PromotionUpdate;
import ch.oliumbi.platform.jublawoma.api.StoryImageModels.StoryImageInput;
import ch.oliumbi.platform.jublawoma.api.StoryImageModels.StoryImageResponse;
import ch.oliumbi.platform.jublawoma.api.StoryImageModels.StoryImageUpdate;
import ch.oliumbi.platform.jublawoma.api.StoryModels.StoryInput;
import ch.oliumbi.platform.jublawoma.api.StoryModels.StoryResponse;
import ch.oliumbi.platform.jublawoma.api.StoryModels.StoryUpdate;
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
@RequestMapping("/api/v1/admin/jublawoma")
public class JublawomaAdminController {

    private final PromotionAdminService promotions;
    private final StoryAdminService stories;
    private final StoryImageAdminService storyImages;
    private final EventAdminService events;
    private final MemberAdminService members;
    private final DonationAdminService donations;
    private final DonationItemAdminService donationItems;
    private final DonationCommitmentAdminService donationCommitments;

    public JublawomaAdminController(PromotionAdminService promotions,
                                    StoryAdminService stories,
                                    StoryImageAdminService storyImages,
                                    EventAdminService events,
                                    MemberAdminService members,
                                    DonationAdminService donations,
                                    DonationItemAdminService donationItems,
                                    DonationCommitmentAdminService donationCommitments) {
        this.promotions = promotions;
        this.stories = stories;
        this.storyImages = storyImages;
        this.events = events;
        this.members = members;
        this.donations = donations;
        this.donationItems = donationItems;
        this.donationCommitments = donationCommitments;
    }

    @GetMapping("/promotions")
    public PagedModel<PromotionResponse> listPromotions(
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        return promotions.list(page, size, search, sort);
    }

    @GetMapping("/promotions/{id}")
    public PromotionResponse getPromotion(@PathVariable UUID id) {
        return promotions.get(id);
    }

    @PostMapping("/promotions")
    @ResponseStatus(HttpStatus.CREATED)
    public PromotionResponse createPromotion(@Valid @RequestBody PromotionInput request) {
        return promotions.create(request);
    }

    @PutMapping("/promotions/{id}")
    public PromotionResponse updatePromotion(@PathVariable UUID id, @Valid @RequestBody PromotionUpdate request) {
        return promotions.update(id, request.values(), request.updatedAt());
    }

    @DeleteMapping("/promotions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePromotion(@PathVariable UUID id) {
        promotions.delete(id);
    }

    @GetMapping("/stories")
    public PagedModel<StoryResponse> listStories(
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        return stories.list(page, size, search, sort);
    }

    @GetMapping("/stories/{id}")
    public StoryResponse getStory(@PathVariable UUID id) {
        return stories.get(id);
    }

    @PostMapping("/stories")
    @ResponseStatus(HttpStatus.CREATED)
    public StoryResponse createStory(@Valid @RequestBody StoryInput request) {
        return stories.create(request);
    }

    @PutMapping("/stories/{id}")
    public StoryResponse updateStory(@PathVariable UUID id, @Valid @RequestBody StoryUpdate request) {
        return stories.update(id, request.values(), request.updatedAt());
    }

    @DeleteMapping("/stories/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteStory(@PathVariable UUID id) {
        stories.delete(id);
    }

    @GetMapping("/story-images")
    public PagedModel<StoryImageResponse> listStoryImages(
            @RequestParam(required = false) String storyId,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        return storyImages.list(storyId, page, size, search, sort);
    }

    @GetMapping("/story-images/{storyId}/{imageId}")
    public StoryImageResponse getStoryImage(@PathVariable UUID storyId, @PathVariable UUID imageId) {
        return storyImages.get(storyId, imageId);
    }

    @PostMapping("/story-images")
    @ResponseStatus(HttpStatus.CREATED)
    public StoryImageResponse createStoryImage(@Valid @RequestBody StoryImageInput request) {
        return storyImages.create(request);
    }

    @PutMapping("/story-images/{storyId}/{imageId}")
    public StoryImageResponse updateStoryImage(@PathVariable UUID storyId,
                                               @PathVariable UUID imageId,
                                               @Valid @RequestBody StoryImageUpdate request) {
        return storyImages.update(storyId, imageId, request.values(), request.updatedAt());
    }

    @DeleteMapping("/story-images/{storyId}/{imageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteStoryImage(@PathVariable UUID storyId, @PathVariable UUID imageId) {
        storyImages.delete(storyId, imageId);
    }

    @GetMapping("/events")
    public PagedModel<EventResponse> listEvents(
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        return events.list(page, size, search, sort);
    }

    @GetMapping("/events/{id}")
    public EventResponse getEvent(@PathVariable UUID id) {
        return events.get(id);
    }

    @PostMapping("/events")
    @ResponseStatus(HttpStatus.CREATED)
    public EventResponse createEvent(@Valid @RequestBody EventInput request) {
        return events.create(request);
    }

    @PutMapping("/events/{id}")
    public EventResponse updateEvent(@PathVariable UUID id, @Valid @RequestBody EventUpdate request) {
        return events.update(id, request.values(), request.updatedAt());
    }

    @DeleteMapping("/events/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEvent(@PathVariable UUID id) {
        events.delete(id);
    }

    @GetMapping("/members")
    public PagedModel<MemberResponse> listMembers(
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        return members.list(page, size, search, sort);
    }

    @GetMapping("/members/{id}")
    public MemberResponse getMember(@PathVariable UUID id) {
        return members.get(id);
    }

    @PostMapping("/members")
    @ResponseStatus(HttpStatus.CREATED)
    public MemberResponse createMember(@Valid @RequestBody MemberInput request) {
        return members.create(request);
    }

    @PutMapping("/members/{id}")
    public MemberResponse updateMember(@PathVariable UUID id, @Valid @RequestBody MemberUpdate request) {
        return members.update(id, request.values(), request.updatedAt());
    }

    @DeleteMapping("/members/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMember(@PathVariable UUID id) {
        members.delete(id);
    }

    @GetMapping("/donations")
    public PagedModel<DonationResponse> listDonations(
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        return donations.list(page, size, search, sort);
    }

    @GetMapping("/donations/{id}")
    public DonationResponse getDonation(@PathVariable UUID id) {
        return donations.get(id);
    }

    @PostMapping("/donations")
    @ResponseStatus(HttpStatus.CREATED)
    public DonationResponse createDonation(@Valid @RequestBody DonationInput request) {
        return donations.create(request);
    }

    @PutMapping("/donations/{id}")
    public DonationResponse updateDonation(@PathVariable UUID id, @Valid @RequestBody DonationUpdate request) {
        return donations.update(id, request.values(), request.updatedAt());
    }

    @DeleteMapping("/donations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDonation(@PathVariable UUID id) {
        donations.delete(id);
    }

    @GetMapping("/donation-items")
    public PagedModel<DonationItemResponse> listDonationItems(
            @RequestParam(required = false) String donationId,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        return donationItems.list(donationId, page, size, search, sort);
    }

    @GetMapping("/donation-items/{id}")
    public DonationItemResponse getDonationItem(@PathVariable UUID id) {
        return donationItems.get(id);
    }

    @PostMapping("/donation-items")
    @ResponseStatus(HttpStatus.CREATED)
    public DonationItemResponse createDonationItem(@Valid @RequestBody DonationItemInput request) {
        return donationItems.create(request);
    }

    @PutMapping("/donation-items/{id}")
    public DonationItemResponse updateDonationItem(@PathVariable UUID id,
                                                   @Valid @RequestBody DonationItemUpdate request) {
        return donationItems.update(id, request.values(), request.updatedAt());
    }

    @DeleteMapping("/donation-items/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDonationItem(@PathVariable UUID id) {
        donationItems.delete(id);
    }

    @GetMapping("/donation-commitments")
    public PagedModel<DonationCommitmentResponse> listDonationCommitments(
            @RequestParam(required = false) String donationId,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        return donationCommitments.list(donationId, page, size, search, sort);
    }

    @GetMapping("/donation-commitments/{id}")
    public DonationCommitmentResponse getDonationCommitment(@PathVariable UUID id) {
        return donationCommitments.get(id);
    }

    @DeleteMapping("/donation-commitments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDonationCommitment(@PathVariable UUID id) {
        donationCommitments.delete(id);
    }
}
