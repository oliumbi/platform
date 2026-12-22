package ch.oliumbi.platform.zelglihof.inquiries;

import ch.oliumbi.platform.shared.studio.StudioSupport;
import ch.oliumbi.platform.zelglihof.inquiries.InquiryStudioModels.InquiryInput;
import ch.oliumbi.platform.zelglihof.inquiries.InquiryStudioModels.InquiryResponse;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ZelglihofInquiryStudioService {

    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "createdAt",
            "updatedAt", "updatedAt",
            "name", "name",
            "status", "status",
            "subject", "subject",
            "email", "email",
            "id", "id");

    private final ZelglihofInquiryRepository inquiries;

    public ZelglihofInquiryStudioService(ZelglihofInquiryRepository inquiries) {
        this.inquiries = inquiries;
    }

    @Transactional(readOnly = true)
    public PagedModel<InquiryResponse> list(String page, String size, String search, String sort) {
        var pageRequest = StudioSupport.pageRequest(page, size, sort, SORTS, "createdAt", true, "id");
        var searchValue = StudioSupport.search(search);
        var result = inquiries.findAll(searchSpec(searchValue), pageRequest);
        return new PagedModel<>(result.map(ZelglihofInquiryStudioService::response));
    }

    @Transactional(readOnly = true)
    public InquiryResponse get(UUID id) {
        return inquiries.findById(id)
                .map(ZelglihofInquiryStudioService::response)
                .orElseThrow(() -> StudioSupport.notFound("Inquiry not found"));
    }

    @Transactional
    public InquiryResponse update(UUID id, InquiryInput input, String expectedUpdatedAt) {
        var expected = StudioSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        var entity = inquiries.findLockedById(id)
                .orElseThrow(() -> StudioSupport.notFound("Inquiry not found"));
        if (!StudioSupport.sameInstant(entity.getUpdatedAt(), expected)) {
            throw StudioSupport.conflict();
        }
        entity.updateStatus(input.status(), StudioSupport.nextTimestamp(entity.getUpdatedAt()));
        try {
            return response(inquiries.saveAndFlush(entity));
        } catch (DataIntegrityViolationException exception) {
            StudioSupport.translateIntegrity(exception);
            return response(entity);
        }
    }

    @Transactional
    public void delete(UUID id) {
        var entity = inquiries.findById(id)
                .orElseThrow(() -> StudioSupport.notFound("Inquiry not found"));
        inquiries.delete(entity);
    }

    private static Specification<InquiryEntity> searchSpec(String search) {
        return (root, query, builder) -> search.isEmpty()
                ? builder.conjunction()
                : builder.like(
                        builder.lower(root.get("name")),
                        StudioSupport.likePattern(search).toLowerCase(Locale.ROOT),
                        '\\');
    }

    private static InquiryResponse response(InquiryEntity entity) {
        return new InquiryResponse(
                StudioSupport.uuid(entity.getId()),
                entity.getStatus(),
                entity.getSubject(),
                entity.getName(),
                entity.getPhone(),
                entity.getEmail(),
                entity.getMessage(),
                StudioSupport.uuid(entity.getSubmissionId()),
                StudioSupport.timestamp(entity.getCreatedAt()),
                StudioSupport.timestamp(entity.getUpdatedAt()));
    }
}
