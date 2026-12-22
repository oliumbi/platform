package ch.oliumbi.platform.messaging.web;

import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import ch.oliumbi.platform.messaging.data.MessageDetailResponse;
import ch.oliumbi.platform.messaging.data.MessageResponse;
import ch.oliumbi.platform.messaging.data.MessageSummaryResponse;
import ch.oliumbi.platform.messaging.service.MessageService;
import ch.oliumbi.platform.shared.web.ApiException;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.data.web.SortDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/studio/messages")
public class StudioMessageController {

    private final MessageService messageService;
    private final IdentityAuthorization authorization;

    public StudioMessageController(MessageService messageService, IdentityAuthorization authorization) {
        this.messageService = messageService;
        this.authorization = authorization;
    }

    @GetMapping
    public PagedModel<MessageResponse> history(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String correlationId,
            @PageableDefault(size = 50)
                    @SortDefault(
                            sort = {"createdAt", "id"},
                            direction = Sort.Direction.DESC)
                    Pageable pageable) {
        this.authorization.requireAdmin(authorization);
        var parsedCorrelationId =
                correlationId == null || correlationId.isBlank() ? null : parseUuid(correlationId, "correlationId");
        return new PagedModel<>(messageService.history(status, parsedCorrelationId, pageable));
    }

    @GetMapping("/summary")
    public MessageSummaryResponse summary(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String correlationId) {
        this.authorization.requireAdmin(authorization);
        if (correlationId == null || correlationId.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", "correlationId is required");
        }
        return messageService.summary(parseUuid(correlationId, "correlationId"));
    }

    @GetMapping("/{id}")
    public MessageDetailResponse get(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireAdmin(authorization);
        return messageService.get(id);
    }

    private static UUID parseUuid(String value, String field) {
        try {
            return UUID.fromString(value.trim());
        } catch (IllegalArgumentException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", field + " must be a UUID");
        }
    }
}
