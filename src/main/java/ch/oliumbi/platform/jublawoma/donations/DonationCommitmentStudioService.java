package ch.oliumbi.platform.jublawoma.donations;

import ch.oliumbi.platform.jublawoma.donations.DonationCommitmentModels.DonationCommitmentResponse;
import ch.oliumbi.platform.shared.studio.StudioSupport;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DonationCommitmentStudioService {

    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "createdAt",
            "updatedAt", "updatedAt",
            "name", "name",
            "donationTitle", "donationTitle",
            "itemName", "itemName",
            "id", "id");

    private final DonationCommitmentRepository commitments;

    public DonationCommitmentStudioService(DonationCommitmentRepository commitments) {
        this.commitments = commitments;
    }

    @Transactional(readOnly = true)
    public PagedModel<DonationCommitmentResponse> list(String donationId,
                                                       String page,
                                                       String size,
                                                       String search,
                                                       String sort) {
        var term = StudioSupport.search(search);
        var pageable = StudioSupport.pageRequest(page, size, sort, SORTS, "createdAt", true, "id");
        var parent = parseOptionalDonationId(donationId);
        var result = query(parent, term, pageable);
        return new PagedModel<>(result.map(DonationCommitmentStudioService::toResponse));
    }

    @Transactional(readOnly = true)
    public DonationCommitmentResponse get(UUID id) {
        return toResponse(find(id));
    }

    @Transactional
    public void delete(UUID id) {
        var entity = find(id);
        commitments.delete(entity);
        commitments.flush();
    }

    static UUID parseOptionalDonationId(String donationId) {
        return donationId == null || donationId.isBlank()
                ? null
                : StudioSupport.parseUuid(donationId, "donationId");
    }

    static DonationCommitmentResponse toResponse(DonationCommitmentEntity entity) {
        return new DonationCommitmentResponse(
                entity.getId().toString(),
                StudioSupport.uuid(entity.getDonationId()),
                StudioSupport.uuid(entity.getDonationItemId()),
                entity.getDonationTitle(),
                entity.getItemName(),
                entity.getItemDetail(),
                DonationItemStudioService.decimal(entity.getItemQuantity()),
                DonationItemStudioService.decimal(entity.getStep()),
                entity.getUnit(),
                entity.getName(),
                entity.getPhone(),
                DonationItemStudioService.decimal(entity.getQuantity()),
                entity.getNote(),
                StudioSupport.uuid(entity.getSubmissionId()),
                StudioSupport.timestamp(entity.getCreatedAt()),
                StudioSupport.timestamp(entity.getUpdatedAt()));
    }

    private Page<DonationCommitmentEntity> query(UUID donationId,
                                                 String search,
                                                 org.springframework.data.domain.Pageable pageable) {
        if (donationId == null) {
            return search.isEmpty()
                    ? commitments.findAll(pageable)
                    : commitments.searchByName(StudioSupport.likePattern(search), pageable);
        }
        return search.isEmpty()
                ? commitments.findByDonationId(donationId, pageable)
                : commitments.searchByDonationIdAndName(
                        donationId, StudioSupport.likePattern(search), pageable);
    }

    private DonationCommitmentEntity find(UUID id) {
        return commitments.findById(id)
                .orElseThrow(() -> StudioSupport.notFound("Donation commitment not found"));
    }
}
