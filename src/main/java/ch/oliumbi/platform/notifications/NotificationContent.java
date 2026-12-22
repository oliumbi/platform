package ch.oliumbi.platform.notifications;

import java.util.UUID;

public record NotificationContent(String event, String site, String entity, UUID entityId, String title, String body) {
}
