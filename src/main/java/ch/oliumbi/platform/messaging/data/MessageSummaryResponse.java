package ch.oliumbi.platform.messaging.data;

public record MessageSummaryResponse(long pending, long processing, long sent, long failed) {
}
