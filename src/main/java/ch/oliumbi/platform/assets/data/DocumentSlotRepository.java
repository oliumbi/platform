package ch.oliumbi.platform.assets.data;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentSlotRepository extends JpaRepository<DocumentSlotEntity, String> {

    List<DocumentSlotEntity> findAllByOrderByKeyAsc();

    List<DocumentSlotEntity> findByDocumentId(UUID documentId);
}
