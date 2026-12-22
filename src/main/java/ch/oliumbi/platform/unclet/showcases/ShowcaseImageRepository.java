package ch.oliumbi.platform.unclet.showcases;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShowcaseImageRepository extends JpaRepository<ShowcaseImageEntity, ShowcaseImageId> {

    List<ShowcaseImageEntity> findByIdShowcaseIdOrderByCreatedAtAscIdImageIdAsc(UUID showcaseId);
}
