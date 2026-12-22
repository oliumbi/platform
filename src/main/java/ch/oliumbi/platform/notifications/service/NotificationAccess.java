package ch.oliumbi.platform.notifications.service;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Pure permission mapping for the account notification inbox and preferences:
 * Studio admins manage every site; site managers only their own site's events.
 */
public final class NotificationAccess {

    public static final String STUDIO_ADMIN = "studio.admin";

    private static final List<String> SITES = List.of("jublawoma", "unclet", "zelglihof", "oliumbi");
    private static final Map<String, String> EVENT_SITES = Map.of(
            "zelglihof.inquiry", "zelglihof",
            "zelglihof.reservation", "zelglihof",
            "unclet.inquiry", "unclet",
            "jublawoma.donation", "jublawoma");

    private NotificationAccess() {
    }

    public static List<String> visibleSites(Collection<String> permissions) {
        var granted = granted(permissions);
        if (granted.contains(STUDIO_ADMIN)) {
            return SITES;
        }
        return SITES.stream()
                .filter(site -> granted.contains(site + ".manage"))
                .toList();
    }

    public static boolean canManage(Collection<String> permissions, String site) {
        var granted = granted(permissions);
        if (granted.contains(STUDIO_ADMIN)) {
            return true;
        }
        return site != null && granted.contains(site + ".manage");
    }

    public static List<String> allowedEvents(Collection<String> permissions) {
        return EVENT_SITES.entrySet().stream()
                .filter(entry -> canManage(permissions, entry.getValue()))
                .map(Map.Entry::getKey)
                .sorted()
                .toList();
    }

    public static boolean isKnownEvent(String event) {
        return event != null && EVENT_SITES.containsKey(event);
    }

    public static String eventSite(String event) {
        return EVENT_SITES.get(event);
    }

    private static Collection<String> granted(Collection<String> permissions) {
        return permissions == null ? List.of() : permissions;
    }
}
