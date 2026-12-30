package ch.oliumbi.platform.maintenance.retention;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.oliumbi.platform.maintenance.config.RetentionProperties;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class RetentionServiceTest {

    private final RetentionCleanupRepository cleanup = mock(RetentionCleanupRepository.class);
    private final RetentionProperties properties = new RetentionProperties();
    private final RetentionService service = new RetentionService(cleanup, properties);

    @Test
    void runLocksAggregatesCountsInOrderAndPassesConfiguredRetentionDays() {
        var days = properties.getDays();
        days.setQueue(31);
        days.setMessage(181);
        days.setSession(31);
        days.setNotification(182);
        days.setAudit(549);
        days.setAnalytics(761);
        days.setProduct(731);
        days.setPendingSubscriber(8);
        days.setUnsubscribedSubscriber(366);
        when(cleanup.deleteQueueMessages(31)).thenReturn(1);
        when(cleanup.deleteMessages(181)).thenReturn(2);
        when(cleanup.deleteSessions(31)).thenReturn(12);
        when(cleanup.deleteAuditEvents(549)).thenReturn(3);
        when(cleanup.deleteNotifications(182)).thenReturn(4);
        when(cleanup.deleteAnalyticsRows(761)).thenReturn(5);
        when(cleanup.deletePendingSubscribers(8)).thenReturn(6);
        when(cleanup.deleteUnsubscribedSubscribers(366)).thenReturn(7);
        when(cleanup.deleteZelglihofInquiries(731)).thenReturn(8);
        when(cleanup.deleteUncletInquiries(731)).thenReturn(9);
        when(cleanup.deleteZelglihofReservations(731)).thenReturn(10);
        when(cleanup.deleteJublawomaDonationCommitments(731)).thenReturn(11);

        var result = service.run();

        assertThat(result).isEqualTo(new RetentionResult(1, 2, 12, 3, 4, 5, 6, 7, 8, 9, 10, 11));
        InOrder order = inOrder(cleanup);
        order.verify(cleanup).lock();
        order.verify(cleanup).deleteQueueMessages(31);
        order.verify(cleanup).deleteMessages(181);
        order.verify(cleanup).deleteSessions(31);
        order.verify(cleanup).deleteAuditEvents(549);
        order.verify(cleanup).deleteNotifications(182);
        order.verify(cleanup).deleteAnalyticsRows(761);
        order.verify(cleanup).deletePendingSubscribers(8);
        order.verify(cleanup).deleteUnsubscribedSubscribers(366);
        order.verify(cleanup).deleteZelglihofInquiries(731);
        order.verify(cleanup).deleteUncletInquiries(731);
        order.verify(cleanup).deleteZelglihofReservations(731);
        order.verify(cleanup).deleteJublawomaDonationCommitments(731);
    }

    @Test
    void purgeSessionsLocksAndDeletesOnlyExpiredSessions() {
        when(cleanup.deleteSessions(30)).thenReturn(4);

        var result = service.purgeSessions();

        assertThat(result).isEqualTo(4);
        InOrder order = inOrder(cleanup);
        order.verify(cleanup).lock();
        order.verify(cleanup).deleteSessions(30);
    }

    @Test
    void runUsesDefaultRetentionDays() {
        service.run();

        verify(cleanup).deleteQueueMessages(30);
        verify(cleanup).deleteMessages(180);
        verify(cleanup).deleteSessions(30);
        verify(cleanup).deleteAuditEvents(548);
        verify(cleanup).deleteNotifications(180);
        verify(cleanup).deleteAnalyticsRows(760);
        verify(cleanup).deletePendingSubscribers(7);
        verify(cleanup).deleteUnsubscribedSubscribers(365);
        verify(cleanup).deleteZelglihofInquiries(730);
        verify(cleanup).deleteUncletInquiries(730);
        verify(cleanup).deleteZelglihofReservations(730);
        verify(cleanup).deleteJublawomaDonationCommitments(730);
    }
}
