package ch.oliumbi.platform.identity.data;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface AccountRepository extends JpaRepository<AccountEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<AccountEntity> findByNameAndEnabledTrue(String name);

    boolean existsByNameOrEmail(String name, String email);

    List<AccountEntity> findByNameOrEmail(String name, String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<AccountEntity> findLockedById(UUID id);
}
