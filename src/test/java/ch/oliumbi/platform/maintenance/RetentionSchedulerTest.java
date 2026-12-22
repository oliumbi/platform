package ch.oliumbi.platform.maintenance;

import ch.oliumbi.platform.maintenance.retention.RetentionScheduler;
import ch.oliumbi.platform.maintenance.retention.RetentionService;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class RetentionSchedulerTest {

    @Test
    void runsRetentionAndLogsFailuresWithoutThrowing() {
        var retention = mock(RetentionService.class);
        var scheduler = new RetentionScheduler(retention);

        scheduler.run();
        verify(retention).run();

        doThrow(new IllegalStateException("database unavailable")).when(retention).run();
        assertThatCode(scheduler::run).doesNotThrowAnyException();
    }
}
