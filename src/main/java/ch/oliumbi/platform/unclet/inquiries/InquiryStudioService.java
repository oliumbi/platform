package ch.oliumbi.platform.unclet.inquiries;

import ch.oliumbi.platform.shared.studio.StudioSupport;
import ch.oliumbi.platform.unclet.inquiries.InquiryStudioModels.InquiryInput;
import ch.oliumbi.platform.unclet.inquiries.InquiryStudioModels.InquiryResponse;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InquiryStudioService {

    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "createdAt",
            "updatedAt", "updatedAt",
            "name", "name",
            "status", "status",
            "email", "email",
            "id", "id");

    private final InquiryRepository inquiries;

    public InquiryStudioService(InquiryRepository inquiries) {
        this.inquiries = inquiries;
    }

    @Transactional(readOnly = true)
    public PagedModel<InquiryResponse> list(String page, String size, String search, String sort) {
        var pageable = StudioSupport.pageRequest(page, size, sort, SORTS, "createdAt", true, "id");
        var term = StudioSupport.search(search);
        var result = term.isEmpty()
                ? inquiries.findAll(pageable)
                : inquiries.findAll(nameMatches(StudioSupport.likePattern(term)), pageable);
        return new PagedModel<>(result.map(InquiryStudioService::response));
    }

    @Transactional(readOnly = true)
    public InquiryResponse get(UUID id) {
        return response(find(id));
    }

    @Transactional
    public InquiryResponse update(UUID id, InquiryInput input, String expectedUpdatedAt) {
        var expected = StudioSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        var entity = inquiries.findForUpdate(id)
                .orElseThrow(() -> StudioSupport.notFound("Inquiry not found"));
        if (!StudioSupport.sameInstant(entity.getUpdatedAt(), expected)) {
            throw StudioSupport.conflict();
        }
        entity.updateStatus(input.status(), StudioSupport.nextTimestamp(entity.getUpdatedAt()));
        try {
            inquiries.flush();
        } catch (DataIntegrityViolationException exception) {
            StudioSupport.translateIntegrity(exception);
        }
        return response(entity);
    }

    @Transactional
    public void delete(UUID id) {
        var entity = inquiries.findById(id)
                .orElseThrow(() -> StudioSupport.notFound("Inquiry not found"));
        try {
            inquiries.delete(entity);
            inquiries.flush();
        } catch (DataIntegrityViolationException exception) {
            StudioSupport.translateIntegrity(exception);
        }
    }

    private InquiryEntity find(UUID id) {
        return inquiries.findById(id)
                .orElseThrow(() -> StudioSupport.notFound("Inquiry not found"));
    }

    private static Specification<InquiryEntity> nameMatches(String pattern) {
        var lowerPattern = pattern.toLowerCase(Locale.ROOT);
        return (root, query, builder) ->
                builder.like(builder.lower(root.<String>get("name")), lowerPattern, '\\');
    }

    private static InquiryResponse response(InquiryEntity entity) {
        return new InquiryResponse(
                entity.getId().toString(),
                entity.getStatus(),
                entity.getName(),
                entity.getEmail(),
                entity.getPhone(),
                StudioSupport.date(entity.getEventOn()),
                entity.getLocation(),
                entity.getGuestCount(),
                entity.getNote(),
                StudioSupport.uuid(entity.getSubmissionId()),
                StudioSupport.timestamp(entity.getCreatedAt()),
                StudioSupport.timestamp(entity.getUpdatedAt()));
    }
}
