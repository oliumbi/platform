package ch.oliumbi.platform.messaging.service;

import ch.oliumbi.platform.messaging.data.MessageAttemptRepository;
import ch.oliumbi.platform.messaging.data.MessageAttemptResponse;
import ch.oliumbi.platform.messaging.data.MessageDetailResponse;
import ch.oliumbi.platform.messaging.data.MessageEntity;
import ch.oliumbi.platform.messaging.data.MessageRepository;
import ch.oliumbi.platform.messaging.data.MessageResponse;
import ch.oliumbi.platform.messaging.data.MessageSummaryResponse;
import ch.oliumbi.platform.messaging.domain.MessageStatus;
import ch.oliumbi.platform.shared.web.ApiException;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class MessageService {

    private final MessageRepository messages;
    private final MessageAttemptRepository attempts;

    public MessageService(MessageRepository messages, MessageAttemptRepository attempts) {
        this.messages = messages;
        this.attempts = attempts;
    }

    public Page<MessageResponse> history(String status, UUID correlationId, Pageable pageable) {
        MessageStatus requestedStatus = parseStatus(status);
        if (status != null && requestedStatus == null) {
            return Page.empty(pageable);
        }
        Page<MessageEntity> page;
        if (correlationId != null) {
            page = requestedStatus == null
                    ? messages.findByCorrelationId(correlationId, pageable)
                    : messages.findByCorrelationIdAndStatus(correlationId, requestedStatus, pageable);
        } else {
            page = requestedStatus == null
                    ? messages.findAll(pageable)
                    : messages.findByStatus(requestedStatus, pageable);
        }
        return page.map(MessageResponse::fromMessage);
    }

    public MessageSummaryResponse summary(UUID correlationId) {
        return new MessageSummaryResponse(
                messages.countByCorrelationIdAndStatus(correlationId, MessageStatus.PENDING),
                messages.countByCorrelationIdAndStatus(correlationId, MessageStatus.PROCESSING),
                messages.countByCorrelationIdAndStatus(correlationId, MessageStatus.SENT),
                messages.countByCorrelationIdAndStatus(correlationId, MessageStatus.FAILED));
    }

    public MessageDetailResponse get(UUID id) {
        var message = messages.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "resource.not_found", "Message not found"));
        var history = attempts.findByMessageIdOrderByAttemptNumber(id).stream()
                .map(MessageAttemptResponse::fromAttempt)
                .toList();
        return new MessageDetailResponse(MessageResponse.fromMessage(message), history);
    }

    private static MessageStatus parseStatus(String status) {
        if (status == null) {
            return null;
        }
        try {
            return MessageStatus.valueOf(status.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
