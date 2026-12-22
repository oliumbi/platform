package ch.oliumbi.platform.jublawoma.members;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.jublawoma.members.MemberModels.MemberInput;
import ch.oliumbi.platform.jublawoma.members.MemberModels.MemberResponse;
import ch.oliumbi.platform.shared.studio.StudioSupport;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MemberStudioService {

    private static final String SITE = "jublawoma";
    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "createdAt",
            "updatedAt", "updatedAt",
            "name", "name",
            "groupName", "groupName",
            "id", "id");

    private final MemberRepository members;
    private final AssetsService images;

    public MemberStudioService(MemberRepository members, AssetsService images) {
        this.members = members;
        this.images = images;
    }

    @Transactional(readOnly = true)
    public PagedModel<MemberResponse> list(String page, String size, String search, String sort) {
        var term = StudioSupport.search(search);
        var pageable = StudioSupport.pageRequest(page, size, sort, SORTS, "createdAt", true, "id");
        var result = term.isEmpty()
                ? members.findAll(pageable)
                : members.searchByName(StudioSupport.likePattern(term), pageable);
        return new PagedModel<>(result.map(MemberStudioService::toResponse));
    }

    @Transactional(readOnly = true)
    public MemberResponse get(UUID id) {
        return toResponse(find(id));
    }

    @Transactional
    public MemberResponse create(MemberInput input) {
        var values = validated(input);
        var now = StudioSupport.now();
        var entity = new MemberEntity(
                UUID.randomUUID(), values.name(), values.leadership(), values.imageId(), values.groupName(), now, now);
        persist(entity);
        return toResponse(entity);
    }

    @Transactional
    public MemberResponse update(UUID id, MemberInput input, String expectedUpdatedAt) {
        var values = validated(input);
        var expected = StudioSupport.parseTimestamp(expectedUpdatedAt, "updatedAt");
        var entity = members.findLockedById(id).orElseThrow(() -> StudioSupport.notFound("Member not found"));
        if (!StudioSupport.sameInstant(entity.getUpdatedAt(), expected)) {
            throw StudioSupport.conflict();
        }
        entity.update(
                values.name(),
                values.leadership(),
                values.imageId(),
                values.groupName(),
                StudioSupport.nextTimestamp(entity.getUpdatedAt()));
        persist(entity);
        return toResponse(entity);
    }

    @Transactional
    public void delete(UUID id) {
        var entity = find(id);
        members.delete(entity);
        members.flush();
    }

    static Validated validate(MemberInput input) {
        var imageId = StudioSupport.parseOptionalUuid(input.imageId(), "imageId");
        return new Validated(input.name(), Boolean.TRUE.equals(input.leadership()), imageId, input.groupName());
    }

    static MemberResponse toResponse(MemberEntity entity) {
        return new MemberResponse(
                entity.getId().toString(),
                entity.getName(),
                entity.isLeadership(),
                StudioSupport.uuid(entity.getImageId()),
                entity.getGroupName(),
                StudioSupport.timestamp(entity.getCreatedAt()),
                StudioSupport.timestamp(entity.getUpdatedAt()));
    }

    private Validated validated(MemberInput input) {
        var values = validate(input);
        if (values.imageId() != null) {
            images.requireImage(values.imageId(), SITE);
        }
        return values;
    }

    private MemberEntity find(UUID id) {
        return members.findById(id).orElseThrow(() -> StudioSupport.notFound("Member not found"));
    }

    private void persist(MemberEntity entity) {
        try {
            members.saveAndFlush(entity);
        } catch (DataIntegrityViolationException exception) {
            StudioSupport.translateIntegrity(exception);
        }
    }

    record Validated(String name, boolean leadership, UUID imageId, String groupName) {}
}
