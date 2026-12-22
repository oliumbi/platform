package ch.oliumbi.platform.zelglihof.articles;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ArticleImageRepository extends JpaRepository<ArticleImageEntity, ArticleImageId>,
        JpaSpecificationExecutor<ArticleImageEntity> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT i FROM ArticleImageEntity i
            WHERE i.id.articleId = :articleId AND i.id.imageId = :imageId
            """)
    Optional<ArticleImageEntity> findLocked(@Param("articleId") UUID articleId,
                                            @Param("imageId") UUID imageId);
}
