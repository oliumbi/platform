package ch.oliumbi.platform.notifications;

import java.util.List;

public record NotificationPreferenceResponse(List<Setting> settings) {

    public record Setting(String event, boolean inApp, boolean email) {
    }
}
