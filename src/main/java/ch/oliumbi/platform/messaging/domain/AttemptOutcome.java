package ch.oliumbi.platform.messaging.domain;

public enum AttemptOutcome {
    SENT,
    RETRY,
    FAILED,
    ABANDONED,
    REJECTED
}
