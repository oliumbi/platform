package ch.oliumbi.platform.identity;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AccountRepository extends JpaRepository<AccountEntity, UUID> {

    Optional<AccountEntity> findByNameAndEnabledTrue(String name);

    boolean existsByNameOrEmail(String name, String email);

    List<AccountEntity> findByNameOrEmail(String name, String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<AccountEntity> findLockedById(UUID id);
}
