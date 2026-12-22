package ch.oliumbi.platform.jublawoma.donations;

import ch.oliumbi.platform.jublawoma.donations.DonationItemModels.DonationItemInput;
import ch.oliumbi.platform.jublawoma.donations.DonationItemModels.DonationItemResponse;
import ch.oliumbi.platform.shared.studio.StudioSupport;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DonationItemStudioService {

    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "createdAt",
            "updatedAt", "updatedAt",
            "name", "name",
            "unit", "unit",
            "id", "id");

    private final DonationItemRepository items;
    private final DonationRepository donations;

    public DonationItemStudioService(DonationItemRepository items, DonationRepository donations) {
        this.items = items;
        this.donations = donations;
    }

    @Transactional(readOnly = true)
    public PagedModel<DonationItemResponse> list(String donationId,
                                                 String page,
                                                 String size,
                                                 String search,
                                                 String sort) {
        var parent = StudioSupport.parseUuid(donationId, "donationId");
        var term = StudioSupport.search(search);
        var pageable = StudioSupport.pageRequest(page, size, sort, SORTS, "createdAt", true, "id");
        var result = term.isEmpty()
                ? items.findByDonationId(parent, pageable)
                : items.searchByName(parent, StudioSupport.likePattern(term), pageable);
        return new PagedModel<>(result.map(DonationItemStudioService::toResponse));
    }

    @Transactional(readOnly = true)
    public DonationItemResponse get(UUID id) {
        return toResponse(find(id));
    }

    @Transactional
    public DonationItemResponse create(DonationItemInput input) {
        var values = validate(input);
        if (!donations.existsById(values.donationId())) {
            throw StudioSupport.notFound("Donation not found");
        }
        var now = StudioSupport.now();
        var entity = new DonationItemEntity(
                UUID.randomUUID(), values.donationId(), values.name(), values.detail(),
                values.quantity(), values.step(), values.unit(), now, now);
        persist(entity);
        return toResponse(entity);
    }

    @Transactional
    public DonationItemResponse update(UUID id, DonationItemInput input, String expectedUpdatedAt) {
        var values = validate(input);
        var entity = items.findLockedById(id)
                .orElseThrow(() -> StudioSupport.notFound("Donation item not found"));
        if (!entity.getDonationId().equals(values.donationId())) {
            throw StudioSupport.validation(
                    "Key does not match the identity columns of jublawoma.donation_item");
        }
        var expected = StudioSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        if (!StudioSupport.sameInstant(entity.getUpdatedAt(), expected)) {
            throw StudioSupport.conflict();
        }
        entity.update(values.name(), values.detail(), values.quantity(), values.step(), values.unit(),
                StudioSupport.nextTimestamp(entity.getUpdatedAt()));
        persist(entity);
        return toResponse(entity);
    }

    @Transactional
    public void delete(UUID id) {
        var entity = find(id);
        items.delete(entity);
        items.flush();
    }

    static Validated validate(DonationItemInput input) {
        var donationId = StudioSupport.parseUuid(input.donationId(), "donationId");
        var quantity = StudioSupport.parseDecimal(input.quantity(), "quantity");
        var step = StudioSupport.parseDecimal(input.step(), "step");
        if (quantity.signum() <= 0) {
            throw StudioSupport.validation("quantity must be positive");
        }
        if (step.signum() <= 0) {
            throw StudioSupport.validation("step must be positive");
        }
        return new Validated(donationId, input.name(), input.detail(), quantity, step, input.unit());
    }

    static DonationItemResponse toResponse(DonationItemEntity entity) {
        return new DonationItemResponse(
                entity.getId().toString(),
                entity.getDonationId().toString(),
                entity.getName(),
                entity.getDetail(),
                decimal(entity.getQuantity()),
                decimal(entity.getStep()),
                entity.getUnit(),
                StudioSupport.timestamp(entity.getCreatedAt()),
                StudioSupport.timestamp(entity.getUpdatedAt()));
    }

    static String decimal(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    private DonationItemEntity find(UUID id) {
        return items.findById(id).orElseThrow(() -> StudioSupport.notFound("Donation item not found"));
    }

    private void persist(DonationItemEntity entity) {
        try {
            items.saveAndFlush(entity);
        } catch (DataIntegrityViolationException exception) {
            StudioSupport.translateIntegrity(exception);
        }
    }

    record Validated(
            UUID donationId,
            String name,
            String detail,
            BigDecimal quantity,
            BigDecimal step,
            String unit) {
    }
}
