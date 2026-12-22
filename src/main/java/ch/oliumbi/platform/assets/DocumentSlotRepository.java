package ch.oliumbi.platform.assets;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DocumentSlotRepository extends JpaRepository<DocumentSlotEntity, String> {

    List<DocumentSlotEntity> findAllByOrderByKeyAsc();

    List<DocumentSlotEntity> findByDocumentId(UUID documentId);
}
