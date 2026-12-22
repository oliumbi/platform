package ch.oliumbi.platform.jublawoma.members;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MemberRepository extends JpaRepository<MemberEntity, UUID> {

    List<MemberEntity> findAllByOrderByNameAscIdAsc();

    @Query("""
            SELECT m FROM MemberEntity m
            WHERE LOWER(m.name) LIKE LOWER(:pattern) ESCAPE '\\'
            """)
    Page<MemberEntity> searchByName(@Param("pattern") String pattern, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<MemberEntity> findLockedById(UUID id);
}
