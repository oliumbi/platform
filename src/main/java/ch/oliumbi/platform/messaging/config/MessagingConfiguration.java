package ch.oliumbi.platform.messaging.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;

@Configuration
public class MessagingConfiguration {

    @Bean
    public MessagingProperties messagingProperties(Environment environment) {
        return MessagingProperties.from(environment);
    }

    // Named separately from the assets module clock and marked primary so shared
    // infrastructure (Spring Modulith moments) still resolves a single Clock bean.
    @Bean("messagingClock")
    @Primary
    public Clock messagingClock() {
        return Clock.systemUTC();
    }
}
