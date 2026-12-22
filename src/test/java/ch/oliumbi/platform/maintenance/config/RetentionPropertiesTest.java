package ch.oliumbi.platform.maintenance.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RetentionPropertiesTest {

    @Test
    void defaultsMatchHousekeepingPolicy() {
        var properties = new RetentionProperties();

        assertThat(properties.isEnabled()).isTrue();
        assertThat(properties.getCron()).isEqualTo("0 0 4 * * SUN");
        assertThat(properties.getDays().getQueue()).isEqualTo(30);
        assertThat(properties.getDays().getMessage()).isEqualTo(180);
        assertThat(properties.getDays().getSession()).isEqualTo(30);
        assertThat(properties.getDays().getNotification()).isEqualTo(180);
        assertThat(properties.getDays().getAudit()).isEqualTo(548);
        assertThat(properties.getDays().getAnalytics()).isEqualTo(760);
        assertThat(properties.getDays().getProduct()).isEqualTo(730);
        assertThat(properties.getDays().getPendingSubscriber()).isEqualTo(7);
        assertThat(properties.getDays().getUnsubscribedSubscriber()).isEqualTo(365);
    }

    @Test
    void configurationValuesRoundTrip() {
        var properties = new RetentionProperties();
        properties.setEnabled(true);
        properties.setCron("0 1 2 * * *");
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

        assertThat(properties.isEnabled()).isTrue();
        assertThat(properties.getCron()).isEqualTo("0 1 2 * * *");
        assertThat(days.getQueue()).isEqualTo(31);
        assertThat(days.getMessage()).isEqualTo(181);
        assertThat(days.getSession()).isEqualTo(31);
        assertThat(days.getNotification()).isEqualTo(182);
        assertThat(days.getAudit()).isEqualTo(549);
        assertThat(days.getAnalytics()).isEqualTo(761);
        assertThat(days.getProduct()).isEqualTo(731);
        assertThat(days.getPendingSubscriber()).isEqualTo(8);
        assertThat(days.getUnsubscribedSubscriber()).isEqualTo(366);
    }
}
