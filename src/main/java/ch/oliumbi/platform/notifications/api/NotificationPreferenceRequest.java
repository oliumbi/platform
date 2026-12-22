package ch.oliumbi.platform.notifications.api;

import java.util.UUID;

public record NotificationPreferenceRequest(UUID accountId, String event, boolean inApp, boolean email) {
}
