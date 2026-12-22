package ch.oliumbi.platform.messaging;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class QueueService {

    private final QueueMessageRepository messages;

    public QueueService(QueueMessageRepository messages) {
        this.messages = messages;
    }

    @Transactional
    public UUID enqueue(EmailMessage message) {
        var id = UUID.randomUUID();
        messages.save(new QueueMessageEntity(id, message, Instant.now()));
        return id;
    }
}
