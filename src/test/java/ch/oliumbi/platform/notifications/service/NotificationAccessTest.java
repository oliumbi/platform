package ch.oliumbi.platform.notifications.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class NotificationAccessTest {

    @Test
    void visibleSitesAreScopedToAdminOrManagedSites() {
        assertThat(NotificationAccess.visibleSites(List.of("studio.admin")))
                .containsExactly("jublawoma", "unclet", "zelglihof", "oliumbi");
        assertThat(NotificationAccess.visibleSites(List.of("zelglihof.manage", "jublawoma.manage")))
                .containsExactly("jublawoma", "zelglihof");
        assertThat(NotificationAccess.visibleSites(List.of("studio.editor"))).isEmpty();
        assertThat(NotificationAccess.visibleSites(null)).isEmpty();
    }

    @Test
    void canManageChecksAdminOrTheExactSitePermission() {
        assertThat(NotificationAccess.canManage(List.of("studio.admin"), "zelglihof"))
                .isTrue();
        assertThat(NotificationAccess.canManage(List.of("zelglihof.manage"), "zelglihof"))
                .isTrue();
        assertThat(NotificationAccess.canManage(List.of("zelglihof.manage"), "unclet"))
                .isFalse();
        assertThat(NotificationAccess.canManage(List.of("zelglihof.manage"), null))
                .isFalse();
        assertThat(NotificationAccess.canManage(null, "zelglihof")).isFalse();
    }

    @Test
    void allowedEventsAreSortedAndFilteredByManagedSite() {
        assertThat(NotificationAccess.allowedEvents(List.of("jublawoma.manage")))
                .containsExactly("jublawoma.donation");
        assertThat(NotificationAccess.allowedEvents(List.of("unclet.manage"))).containsExactly("unclet.inquiry");
        assertThat(NotificationAccess.allowedEvents(List.of("zelglihof.manage")))
                .containsExactly("zelglihof.inquiry", "zelglihof.reservation");
        assertThat(NotificationAccess.allowedEvents(List.of("studio.admin")))
                .containsExactly("jublawoma.donation", "unclet.inquiry", "zelglihof.inquiry", "zelglihof.reservation");
        assertThat(NotificationAccess.allowedEvents(List.of())).isEmpty();
        assertThat(NotificationAccess.allowedEvents(null)).isEmpty();
    }

    @Test
    void knowsEventSitesAndRejectsUnknownEvents() {
        assertThat(NotificationAccess.isKnownEvent("jublawoma.donation")).isTrue();
        assertThat(NotificationAccess.isKnownEvent("unknown.event")).isFalse();
        assertThat(NotificationAccess.isKnownEvent(null)).isFalse();
        assertThat(NotificationAccess.eventSite("zelglihof.inquiry")).isEqualTo("zelglihof");
        assertThat(NotificationAccess.eventSite("unknown.event")).isNull();
    }
}
