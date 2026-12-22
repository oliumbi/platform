package ch.oliumbi.platform.messaging.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ch.oliumbi.platform.messaging.api.EmailMessage;
import ch.oliumbi.platform.messaging.data.MessageAttemptEntity;
import ch.oliumbi.platform.messaging.data.MessageAttemptRepository;
import ch.oliumbi.platform.messaging.data.MessageAttemptResponse;
import ch.oliumbi.platform.messaging.data.MessageDetailResponse;
import ch.oliumbi.platform.messaging.data.MessageEntity;
import ch.oliumbi.platform.messaging.data.MessageRepository;
import ch.oliumbi.platform.messaging.data.MessageResponse;
import ch.oliumbi.platform.messaging.data.QueueMessageEntity;
import ch.oliumbi.platform.messaging.domain.AttemptOutcome;
import ch.oliumbi.platform.messaging.domain.DeliveryState;
import ch.oliumbi.platform.messaging.domain.FailureDetail;
import ch.oliumbi.platform.messaging.domain.MessageStatus;
import ch.oliumbi.platform.shared.web.ApiException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;

class MessageServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-25T10:00:00Z");
    private static final UUID ID = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final Pageable PAGEABLE = PageRequest.of(0, 10);

    private final MessageRepository messages = mock(MessageRepository.class);
    private final MessageAttemptRepository attempts = mock(MessageAttemptRepository.class);
    private final MessageService service = new MessageService(messages, attempts);

    private static MessageEntity pendingMessage() {
        var queued = new QueueMessageEntity(
                UUID.randomUUID(),
                new EmailMessage(
                        "zelglihof",
                        "hof@zelglihof.ch",
                        "visitor@example.com",
                        null,
                        "Neue Hofanfrage",
                        "details",
                        null,
                        "default",
                        null),
                NOW.minusSeconds(60));
        return new MessageEntity(queued, new DeliveryState.Pending(0, NOW));
    }

    @Test
    void anUnknownStatusFilterReturnsAnEmptyPage() {
        var page = service.history("nonsense", null, PAGEABLE);

        assertThat(page).isEmpty();
        verifyNoInteractions(messages, attempts);
    }

    @Test
    void historyWithoutAStatusListsEveryMessage() {
        var message = pendingMessage();
        when(messages.findAll(PAGEABLE)).thenReturn(new PageImpl<>(List.of(message), PAGEABLE, 1));

        var page = service.history(null, null, PAGEABLE);

        verify(messages).findAll(PAGEABLE);
        verify(messages, never()).findByStatus(any(), any());
        assertThat(page).singleElement().extracting(MessageResponse::status).isEqualTo("pending");
    }

    @Test
    void historyMapsTheStatusFilterCaseInsensitively() {
        when(messages.findByStatus(MessageStatus.SENT, PAGEABLE)).thenReturn(new PageImpl<>(List.of(), PAGEABLE, 0));

        service.history("sent", null, PAGEABLE);
        service.history("SENT", null, PAGEABLE);

        verify(messages, times(2)).findByStatus(MessageStatus.SENT, PAGEABLE);
        verify(messages, never()).findAll(any(Pageable.class));
    }

    @Test
    void summaryCountsTheCorrelationStates() {
        when(messages.countByCorrelationIdAndStatus(ID, MessageStatus.PENDING)).thenReturn(1L);
        when(messages.countByCorrelationIdAndStatus(ID, MessageStatus.PROCESSING))
                .thenReturn(2L);
        when(messages.countByCorrelationIdAndStatus(ID, MessageStatus.SENT)).thenReturn(3L);
        when(messages.countByCorrelationIdAndStatus(ID, MessageStatus.FAILED)).thenReturn(4L);

        var summary = service.summary(ID);

        assertThat(summary.pending()).isEqualTo(1);
        assertThat(summary.processing()).isEqualTo(2);
        assertThat(summary.sent()).isEqualTo(3);
        assertThat(summary.failed()).isEqualTo(4);
    }

    @Test
    void getRejectsAnUnknownMessage() {
        when(messages.findById(ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(ID)).isInstanceOfSatisfying(ApiException.class, exception -> {
            assertThat(exception.status()).isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(exception.code()).isEqualTo("resource.not_found");
        });
    }

    @Test
    void getMapsTheAttemptHistory() {
        var abandoned = new MessageAttemptEntity(ID, 2, NOW);
        abandoned.finish(AttemptOutcome.ABANDONED, Optional.of(FailureDetail.abandoned()), NOW);
        var message = pendingMessage();
        when(messages.findById(ID)).thenReturn(Optional.of(message));
        when(attempts.findByMessageIdOrderByAttemptNumber(ID)).thenReturn(List.of(abandoned));

        var detail = service.get(ID);

        assertThat(detail).isInstanceOf(MessageDetailResponse.class);
        assertThat(detail.message().status()).isEqualTo("pending");
        assertThat(detail.attempts()).singleElement().satisfies((MessageAttemptResponse attempt) -> {
            assertThat(attempt.attemptNumber()).isEqualTo(2);
            assertThat(attempt.outcome()).isEqualTo("abandoned");
            assertThat(attempt.detail()).isEqualTo(FailureDetail.abandoned());
            assertThat(attempt.startedAt()).isEqualTo(NOW);
            assertThat(attempt.finishedAt()).isEqualTo(NOW);
        });
    }
}
