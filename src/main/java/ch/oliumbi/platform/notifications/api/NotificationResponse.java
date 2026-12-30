package ch.oliumbi.platform.notifications.api;

import ch.oliumbi.platform.notifications.data.NotificationEntity;
import ch.oliumbi.platform.shared.web.Timestamps;
import java.util.List;

public record NotificationResponse(
        String id,
        String site,
        String event,
        String entity,
        String entityId,
        String title,
        String body,
        String createdAt,
        String readAt) {

    public static NotificationResponse from(NotificationEntity entity) {
        return new NotificationResponse(
                entity.getId().toString(),
                entity.getSite(),
                entity.getEvent(),
                entity.getEntity(),
                entity.getEntityId() == null ? null : entity.getEntityId().toString(),
                entity.getTitle(),
                entity.getBody(),
                Timestamps.iso(entity.getCreatedAt()),
                Timestamps.iso(entity.getReadAt()));
    }

    public record ListResponse(List<NotificationResponse> items) {}
}
