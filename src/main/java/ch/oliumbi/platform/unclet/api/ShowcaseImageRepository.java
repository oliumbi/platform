package ch.oliumbi.platform.unclet.api;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ShowcaseImageRepository extends JpaRepository<ShowcaseImageEntity, ShowcaseImageId> {

    List<ShowcaseImageEntity> findByIdShowcaseIdOrderByCreatedAtAscIdImageIdAsc(UUID showcaseId);
}
