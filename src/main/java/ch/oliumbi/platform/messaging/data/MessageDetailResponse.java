package ch.oliumbi.platform.messaging.data;

import java.util.List;

public record MessageDetailResponse(MessageResponse message, List<MessageAttemptResponse> attempts) {
}
