package ch.oliumbi.platform.messaging.data;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MessageAttemptRepository extends JpaRepository<MessageAttemptEntity, UUID> {

    List<MessageAttemptEntity> findByMessageIdOrderByAttemptNumber(UUID messageId);

    Optional<MessageAttemptEntity> findByMessageIdAndAttemptNumber(UUID messageId, int attemptNumber);
}
