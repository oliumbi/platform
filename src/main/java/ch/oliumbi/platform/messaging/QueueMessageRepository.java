package ch.oliumbi.platform.messaging;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface QueueMessageRepository extends JpaRepository<QueueMessageEntity, UUID> {
}
