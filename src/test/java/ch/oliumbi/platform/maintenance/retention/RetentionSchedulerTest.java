package ch.oliumbi.platform.maintenance.retention;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class RetentionSchedulerTest {

    @Test
    void recordsSuccessAfterRetentionRuns() {
        var retention = mock(RetentionService.class);
        var metrics = mock(RetentionMetrics.class);
        var scheduler = new RetentionScheduler(retention, metrics);

        scheduler.run();

        verify(retention).run();
        verify(metrics).recordSuccess(any(Instant.class));
        verify(metrics, never()).recordFailure();
    }

    @Test
    void logsAndRecordsFailuresWithoutThrowing() {
        var retention = mock(RetentionService.class);
        var metrics = mock(RetentionMetrics.class);
        var scheduler = new RetentionScheduler(retention, metrics);
        doThrow(new IllegalStateException("database unavailable"))
                .when(retention)
                .run();

        assertThatCode(scheduler::run).doesNotThrowAnyException();

        verify(metrics, never()).recordSuccess(any(Instant.class));
        verify(metrics).recordFailure();
    }

    @Test
    void hourlySessionPurgeRunsIndependentlyAndLogsFailures() {
        var retention = mock(RetentionService.class);
        var metrics = mock(RetentionMetrics.class);
        var scheduler = new RetentionScheduler(retention, metrics);
        doThrow(new IllegalStateException("database unavailable"))
                .when(retention)
                .purgeSessions();

        assertThatCode(scheduler::purgeSessions).doesNotThrowAnyException();

        verify(retention).purgeSessions();
        verify(metrics, never()).recordFailure();
    }
}
