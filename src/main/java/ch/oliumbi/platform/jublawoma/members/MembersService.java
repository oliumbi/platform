package ch.oliumbi.platform.jublawoma.members;

import ch.oliumbi.platform.assets.api.AssetsService;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MembersService {

    private final MemberRepository members;
    private final AssetsService assets;

    public MembersService(MemberRepository members, AssetsService assets) {
        this.members = members;
        this.assets = assets;
    }

    @Transactional(readOnly = true)
    public MembersResponse all() {
        var records = members.findAllByOrderByNameAscIdAsc();
        var images = assets.publicImages(records.stream()
                .map(MemberEntity::getImageId)
                .filter(Objects::nonNull)
                .toList());
        return new MembersResponse(records.stream()
                .map(member -> new MemberSummary(
                        member.getId().toString(),
                        member.getName(),
                        member.getGroupName(),
                        member.isLeadership(),
                        assets.find(images, member.getImageId())))
                .toList());
    }
}
