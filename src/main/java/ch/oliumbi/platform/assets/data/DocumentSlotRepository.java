package ch.oliumbi.platform.assets.data;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DocumentSlotRepository extends JpaRepository<DocumentSlotEntity, String> {

    List<DocumentSlotEntity> findAllByOrderByKeyAsc();

    List<DocumentSlotEntity> findByDocumentId(UUID documentId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            INSERT INTO jublawoma.document_slot (key, document_id, created_at, updated_at)
            VALUES (:key, :documentId, now(), now())
            ON CONFLICT (key) DO UPDATE
            SET document_id = EXCLUDED.document_id, updated_at = now()
            """, nativeQuery = true)
    int upsert(@Param("key") String key, @Param("documentId") UUID documentId);
}
