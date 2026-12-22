package ch.oliumbi.platform.notifications.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record NotificationPreferenceRequest(
        UUID accountId,
        @NotBlank String event,
        @NotNull Boolean inApp,
        @NotNull Boolean email) {}
