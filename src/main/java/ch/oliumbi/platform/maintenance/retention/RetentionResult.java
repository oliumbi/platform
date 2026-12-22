package ch.oliumbi.platform.maintenance.retention;

public record RetentionResult(
        int queueMessages,
        int messages,
        int sessions,
        int auditEvents,
        int notifications,
        int analyticsRows,
        int pendingSubscribers,
        int unsubscribedSubscribers,
        int zelglihofInquiries,
        int uncletInquiries,
        int zelglihofReservations,
        int jublawomaDonationCommitments) {}
