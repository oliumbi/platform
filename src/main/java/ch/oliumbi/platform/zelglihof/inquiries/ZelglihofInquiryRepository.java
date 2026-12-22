package ch.oliumbi.platform.zelglihof.inquiries;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ZelglihofInquiryRepository
        extends JpaRepository<InquiryEntity, UUID>, JpaSpecificationExecutor<InquiryEntity> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM ZelglihofInquiryEntity i WHERE i.id = :id")
    Optional<InquiryEntity> findLockedById(@Param("id") UUID id);
}
