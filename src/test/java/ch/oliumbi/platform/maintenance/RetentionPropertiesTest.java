package ch.oliumbi.platform.maintenance;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RetentionPropertiesTest {

    @Test
    void defaultsMatchHousekeepingPolicy() {
        var properties = new RetentionProperties();

        assertThat(properties.isEnabled()).isFalse();
        assertThat(properties.getCron()).isEqualTo("0 0 4 * * SUN");
        assertThat(properties.getDays().getQueue()).isEqualTo(30);
        assertThat(properties.getDays().getMessage()).isEqualTo(180);
        assertThat(properties.getDays().getNotification()).isEqualTo(180);
        assertThat(properties.getDays().getAudit()).isEqualTo(548);
        assertThat(properties.getDays().getAnalytics()).isEqualTo(760);
        assertThat(properties.getDays().getProduct()).isEqualTo(730);
        assertThat(properties.getDays().getPendingSubscriber()).isEqualTo(7);
        assertThat(properties.getDays().getUnsubscribedSubscriber()).isEqualTo(365);
    }
}
