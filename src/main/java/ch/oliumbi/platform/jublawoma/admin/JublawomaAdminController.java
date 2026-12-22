package ch.oliumbi.platform.jublawoma.admin;

import ch.oliumbi.platform.identity.api.AuditRecorder;
import ch.oliumbi.platform.jublawoma.donations.DonationAdminService;
import ch.oliumbi.platform.jublawoma.donations.DonationCommitmentAdminService;
import ch.oliumbi.platform.jublawoma.donations.DonationCommitmentModels.DonationCommitmentResponse;
import ch.oliumbi.platform.jublawoma.donations.DonationItemAdminService;
import ch.oliumbi.platform.jublawoma.donations.DonationItemModels.DonationItemInput;
import ch.oliumbi.platform.jublawoma.donations.DonationItemModels.DonationItemResponse;
import ch.oliumbi.platform.jublawoma.donations.DonationItemModels.DonationItemUpdate;
import ch.oliumbi.platform.jublawoma.donations.DonationModels.DonationInput;
import ch.oliumbi.platform.jublawoma.donations.DonationModels.DonationResponse;
import ch.oliumbi.platform.jublawoma.donations.DonationModels.DonationUpdate;
import ch.oliumbi.platform.jublawoma.events.EventAdminService;
import ch.oliumbi.platform.jublawoma.events.EventModels.EventInput;
import ch.oliumbi.platform.jublawoma.events.EventModels.EventResponse;
import ch.oliumbi.platform.jublawoma.events.EventModels.EventUpdate;
import ch.oliumbi.platform.jublawoma.members.MemberAdminService;
import ch.oliumbi.platform.jublawoma.members.MemberModels.MemberInput;
import ch.oliumbi.platform.jublawoma.members.MemberModels.MemberResponse;
import ch.oliumbi.platform.jublawoma.members.MemberModels.MemberUpdate;
import ch.oliumbi.platform.jublawoma.promotions.PromotionAdminService;
import ch.oliumbi.platform.jublawoma.promotions.PromotionModels.PromotionInput;
import ch.oliumbi.platform.jublawoma.promotions.PromotionModels.PromotionResponse;
import ch.oliumbi.platform.jublawoma.promotions.PromotionModels.PromotionUpdate;
import ch.oliumbi.platform.jublawoma.stories.StoryAdminService;
import ch.oliumbi.platform.jublawoma.stories.StoryImageAdminService;
import ch.oliumbi.platform.jublawoma.stories.StoryImageModels.StoryImageInput;
import ch.oliumbi.platform.jublawoma.stories.StoryImageModels.StoryImageResponse;
import ch.oliumbi.platform.jublawoma.stories.StoryImageModels.StoryImageUpdate;
import ch.oliumbi.platform.jublawoma.stories.StoryModels.StoryInput;
import ch.oliumbi.platform.jublawoma.stories.StoryModels.StoryResponse;
import ch.oliumbi.platform.jublawoma.stories.StoryModels.StoryUpdate;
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
@RequestMapping("/api/v1/admin/jublawoma")
public class JublawomaAdminController {

    private static final String AUDIT_SITE = "jublawoma";

    private final PromotionAdminService promotions;
    private final StoryAdminService stories;
    private final StoryImageAdminService storyImages;
    private final EventAdminService events;
    private final MemberAdminService members;
    private final DonationAdminService donations;
    private final DonationItemAdminService donationItems;
    private final DonationCommitmentAdminService donationCommitments;
    private final AuditRecorder audits;

    public JublawomaAdminController(PromotionAdminService promotions,
                                    StoryAdminService stories,
                                    StoryImageAdminService storyImages,
                                    EventAdminService events,
                                    MemberAdminService members,
                                    DonationAdminService donations,
                                    DonationItemAdminService donationItems,
                                    DonationCommitmentAdminService donationCommitments,
                                    AuditRecorder audits) {
        this.promotions = promotions;
        this.stories = stories;
        this.storyImages = storyImages;
        this.events = events;
        this.members = members;
        this.donations = donations;
        this.donationItems = donationItems;
        this.donationCommitments = donationCommitments;
        this.audits = audits;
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
    public PromotionResponse createPromotion(HttpServletRequest request,
                                             @Valid @RequestBody PromotionInput body) {
        var created = promotions.create(body);
        audit(request, "promotion.create", "promotion", created.id(), null);
        return created;
    }

    @PutMapping("/promotions/{id}")
    public PromotionResponse updatePromotion(HttpServletRequest request, @PathVariable UUID id,
                                             @Valid @RequestBody PromotionUpdate body) {
        var updated = promotions.update(id, body.values(), body.updatedAt());
        audit(request, "promotion.update", "promotion", id.toString(), null);
        return updated;
    }

    @DeleteMapping("/promotions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePromotion(HttpServletRequest request, @PathVariable UUID id) {
        promotions.delete(id);
        audit(request, "promotion.delete", "promotion", id.toString(), null);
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
    public StoryResponse createStory(HttpServletRequest request, @Valid @RequestBody StoryInput body) {
        var created = stories.create(body);
        audit(request, "story.create", "story", created.id(), null);
        return created;
    }

    @PutMapping("/stories/{id}")
    public StoryResponse updateStory(HttpServletRequest request, @PathVariable UUID id,
                                     @Valid @RequestBody StoryUpdate body) {
        var updated = stories.update(id, body.values(), body.updatedAt());
        audit(request, "story.update", "story", id.toString(), null);
        return updated;
    }

    @DeleteMapping("/stories/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteStory(HttpServletRequest request, @PathVariable UUID id) {
        stories.delete(id);
        audit(request, "story.delete", "story", id.toString(), null);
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
    public StoryImageResponse createStoryImage(HttpServletRequest request,
                                               @Valid @RequestBody StoryImageInput body) {
        var created = storyImages.create(body);
        audit(request, "story-image.create", "story-image", composite(created.storyId(), created.imageId()), null);
        return created;
    }

    @PutMapping("/story-images/{storyId}/{imageId}")
    public StoryImageResponse updateStoryImage(HttpServletRequest request, @PathVariable UUID storyId,
                                               @PathVariable UUID imageId,
                                               @Valid @RequestBody StoryImageUpdate body) {
        var updated = storyImages.update(storyId, imageId, body.values(), body.updatedAt());
        audit(request, "story-image.update", "story-image", composite(storyId, imageId), null);
        return updated;
    }

    @DeleteMapping("/story-images/{storyId}/{imageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteStoryImage(HttpServletRequest request, @PathVariable UUID storyId, @PathVariable UUID imageId) {
        storyImages.delete(storyId, imageId);
        audit(request, "story-image.delete", "story-image", composite(storyId, imageId), null);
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
    public EventResponse createEvent(HttpServletRequest request, @Valid @RequestBody EventInput body) {
        var created = events.create(body);
        audit(request, "event.create", "event", created.id(), null);
        return created;
    }

    @PutMapping("/events/{id}")
    public EventResponse updateEvent(HttpServletRequest request, @PathVariable UUID id,
                                     @Valid @RequestBody EventUpdate body) {
        var updated = events.update(id, body.values(), body.updatedAt());
        audit(request, "event.update", "event", id.toString(), null);
        return updated;
    }

    @DeleteMapping("/events/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEvent(HttpServletRequest request, @PathVariable UUID id) {
        events.delete(id);
        audit(request, "event.delete", "event", id.toString(), null);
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
    public MemberResponse createMember(HttpServletRequest request, @Valid @RequestBody MemberInput body) {
        var created = members.create(body);
        audit(request, "member.create", "member", created.id(), null);
        return created;
    }

    @PutMapping("/members/{id}")
    public MemberResponse updateMember(HttpServletRequest request, @PathVariable UUID id,
                                       @Valid @RequestBody MemberUpdate body) {
        var updated = members.update(id, body.values(), body.updatedAt());
        audit(request, "member.update", "member", id.toString(), null);
        return updated;
    }

    @DeleteMapping("/members/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMember(HttpServletRequest request, @PathVariable UUID id) {
        members.delete(id);
        audit(request, "member.delete", "member", id.toString(), null);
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
    public DonationResponse createDonation(HttpServletRequest request, @Valid @RequestBody DonationInput body) {
        var created = donations.create(body);
        audit(request, "donation.create", "donation", created.id(), null);
        return created;
    }

    @PutMapping("/donations/{id}")
    public DonationResponse updateDonation(HttpServletRequest request, @PathVariable UUID id,
                                           @Valid @RequestBody DonationUpdate body) {
        var updated = donations.update(id, body.values(), body.updatedAt());
        audit(request, "donation.update", "donation", id.toString(), null);
        return updated;
    }

    @DeleteMapping("/donations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDonation(HttpServletRequest request, @PathVariable UUID id) {
        donations.delete(id);
        audit(request, "donation.delete", "donation", id.toString(), null);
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
    public DonationItemResponse createDonationItem(HttpServletRequest request,
                                                   @Valid @RequestBody DonationItemInput body) {
        var created = donationItems.create(body);
        audit(request, "donation-item.create", "donation-item", created.id(), null);
        return created;
    }

    @PutMapping("/donation-items/{id}")
    public DonationItemResponse updateDonationItem(HttpServletRequest request, @PathVariable UUID id,
                                                   @Valid @RequestBody DonationItemUpdate body) {
        var updated = donationItems.update(id, body.values(), body.updatedAt());
        audit(request, "donation-item.update", "donation-item", id.toString(), null);
        return updated;
    }

    @DeleteMapping("/donation-items/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDonationItem(HttpServletRequest request, @PathVariable UUID id) {
        donationItems.delete(id);
        audit(request, "donation-item.delete", "donation-item", id.toString(), null);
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
    public void deleteDonationCommitment(HttpServletRequest request, @PathVariable UUID id) {
        donationCommitments.delete(id);
        audit(request, "donation-commitment.delete", "donation-commitment", id.toString(), null);
    }

    private void audit(HttpServletRequest request, String action, String entity, String entityId, String summary) {
        audits.record(JublawomaAdminAuthorization.requireActor(request), AUDIT_SITE, action, entity, entityId, summary);
    }

    private static String composite(Object first, Object second) {
        return first + "/" + second;
    }
}
