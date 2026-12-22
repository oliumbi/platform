package ch.oliumbi.platform.jublawoma.donations;

import ch.oliumbi.platform.jublawoma.donations.DonationModels.DonationInput;
import ch.oliumbi.platform.jublawoma.donations.DonationModels.DonationResponse;
import ch.oliumbi.platform.shared.studio.StudioSupport;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DonationStudioService {

    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "createdAt",
            "updatedAt", "updatedAt",
            "title", "title",
            "startsAt", "startsAt",
            "endsAt", "endsAt",
            "id", "id");

    private final DonationRepository donations;

    public DonationStudioService(DonationRepository donations) {
        this.donations = donations;
    }

    @Transactional(readOnly = true)
    public PagedModel<DonationResponse> list(String page, String size, String search, String sort) {
        var term = StudioSupport.search(search);
        var pageable = StudioSupport.pageRequest(page, size, sort, SORTS, "createdAt", true, "id");
        var result = term.isEmpty()
                ? donations.findAll(pageable)
                : donations.searchByTitle(StudioSupport.likePattern(term), pageable);
        return new PagedModel<>(result.map(DonationStudioService::toResponse));
    }

    @Transactional(readOnly = true)
    public DonationResponse get(UUID id) {
        return toResponse(find(id));
    }

    @Transactional
    public DonationResponse create(DonationInput input) {
        var values = validate(input);
        var now = StudioSupport.now();
        var entity = new DonationEntity(
                UUID.randomUUID(),
                values.title(),
                values.description(),
                values.contact(),
                values.startsAt(),
                values.endsAt(),
                now,
                now);
        persist(entity);
        return toResponse(entity);
    }

    @Transactional
    public DonationResponse update(UUID id, DonationInput input, String expectedUpdatedAt) {
        var values = validate(input);
        var expected = StudioSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        var entity = donations.findLockedById(id).orElseThrow(() -> StudioSupport.notFound("Donation not found"));
        if (!StudioSupport.sameInstant(entity.getUpdatedAt(), expected)) {
            throw StudioSupport.conflict();
        }
        entity.update(
                values.title(),
                values.description(),
                values.contact(),
                values.startsAt(),
                values.endsAt(),
                StudioSupport.nextTimestamp(entity.getUpdatedAt()));
        persist(entity);
        return toResponse(entity);
    }

    @Transactional
    public void delete(UUID id) {
        var entity = find(id);
        donations.delete(entity);
        donations.flush();
    }

    static Validated validate(DonationInput input) {
        var startsAt = StudioSupport.parseTimestamp(input.startsAt(), "startsAt");
        var endsAt = StudioSupport.parseTimestamp(input.endsAt(), "endsAt");
        StudioSupport.requireTimestampRange(startsAt, endsAt);
        return new Validated(input.title(), input.description(), input.contact(), startsAt, endsAt);
    }

    static DonationResponse toResponse(DonationEntity entity) {
        return new DonationResponse(
                entity.getId().toString(),
                entity.getTitle(),
                entity.getDescription(),
                entity.getContact(),
                StudioSupport.timestamp(entity.getStartsAt()),
                StudioSupport.timestamp(entity.getEndsAt()),
                StudioSupport.timestamp(entity.getCreatedAt()),
                StudioSupport.timestamp(entity.getUpdatedAt()));
    }

    private DonationEntity find(UUID id) {
        return donations.findById(id).orElseThrow(() -> StudioSupport.notFound("Donation not found"));
    }

    private void persist(DonationEntity entity) {
        try {
            donations.saveAndFlush(entity);
        } catch (DataIntegrityViolationException exception) {
            StudioSupport.translateIntegrity(exception);
        }
    }

    record Validated(
            String title, String description, String contact, OffsetDateTime startsAt, OffsetDateTime endsAt) {}
}
