package ch.oliumbi.platform.notifications.api;

import java.util.UUID;

public record NotificationRecipient(UUID accountId, String name, String email, boolean inApp, boolean emailEnabled) {
}
