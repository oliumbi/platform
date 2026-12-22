package ch.oliumbi.platform.notifications;

import java.util.UUID;

public record NotificationRecipient(UUID accountId, String name, String email, boolean inApp, boolean emailEnabled) {
}
