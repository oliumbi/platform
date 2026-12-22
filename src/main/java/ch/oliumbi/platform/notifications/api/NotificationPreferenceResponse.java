package ch.oliumbi.platform.notifications.api;

import java.util.List;

public record NotificationPreferenceResponse(List<Setting> settings) {

    public record Setting(String event, boolean inApp, boolean email) {
    }
}
