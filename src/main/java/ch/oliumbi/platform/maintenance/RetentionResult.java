package ch.oliumbi.platform.maintenance;

public record RetentionResult(
        int queueMessages,
        int messages,
        int auditEvents,
        int notifications,
        int analyticsRows,
        int pendingSubscribers,
        int unsubscribedSubscribers,
        int zelglihofInquiries,
        int uncletInquiries,
        int zelglihofReservations,
        int jublawomaDonationCommitments) {
}
