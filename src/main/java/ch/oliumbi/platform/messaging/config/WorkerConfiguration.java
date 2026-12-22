package ch.oliumbi.platform.messaging.config;

import ch.oliumbi.platform.messaging.domain.DeliveryStateMachine;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

@Configuration
@EnableScheduling
@EnableConfigurationProperties(WorkerProperties.class)
public class WorkerConfiguration {

    @Bean
    public DeliveryStateMachine deliveryStateMachine(WorkerProperties properties) {
        return new DeliveryStateMachine(properties.leaseDuration(), properties.retryDelays());
    }

    /**
     * One thread per loop so a full delivery batch cannot starve intake.
     */
    @Bean
    public ThreadPoolTaskScheduler taskScheduler() {
        var scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(2);
        scheduler.setThreadNamePrefix("messaging-worker-");
        // A deploy must not cut an SMTP send in half: finish the in-flight item
        // and let the lease expiry handle anything longer.
        scheduler.setWaitForTasksToCompleteOnShutdown(true);
        scheduler.setAwaitTerminationSeconds(30);
        return scheduler;
    }
}
