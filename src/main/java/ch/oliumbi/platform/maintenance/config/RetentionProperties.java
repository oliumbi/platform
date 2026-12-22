package ch.oliumbi.platform.maintenance.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "platform.retention")
public class RetentionProperties {

    private boolean enabled = true;
    private String cron = "0 0 4 * * SUN";

    @Valid
    private final Days days = new Days();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getCron() {
        return cron;
    }

    public void setCron(String cron) {
        this.cron = cron;
    }

    public Days getDays() {
        return days;
    }

    public static class Days {

        @Min(1)
        private int queue = 30;

        @Min(1)
        private int message = 180;

        @Min(1)
        private int session = 30;

        @Min(1)
        private int notification = 180;

        @Min(1)
        private int audit = 548;

        @Min(1)
        private int analytics = 760;

        @Min(1)
        private int product = 730;

        @Min(1)
        private int pendingSubscriber = 7;

        @Min(1)
        private int unsubscribedSubscriber = 365;

        public int getQueue() {
            return queue;
        }

        public void setQueue(int queue) {
            this.queue = queue;
        }

        public int getMessage() {
            return message;
        }

        public void setMessage(int message) {
            this.message = message;
        }

        public int getSession() {
            return session;
        }

        public void setSession(int session) {
            this.session = session;
        }

        public int getNotification() {
            return notification;
        }

        public void setNotification(int notification) {
            this.notification = notification;
        }

        public int getAudit() {
            return audit;
        }

        public void setAudit(int audit) {
            this.audit = audit;
        }

        public int getAnalytics() {
            return analytics;
        }

        public void setAnalytics(int analytics) {
            this.analytics = analytics;
        }

        public int getProduct() {
            return product;
        }

        public void setProduct(int product) {
            this.product = product;
        }

        public int getPendingSubscriber() {
            return pendingSubscriber;
        }

        public void setPendingSubscriber(int pendingSubscriber) {
            this.pendingSubscriber = pendingSubscriber;
        }

        public int getUnsubscribedSubscriber() {
            return unsubscribedSubscriber;
        }

        public void setUnsubscribedSubscriber(int unsubscribedSubscriber) {
            this.unsubscribedSubscriber = unsubscribedSubscriber;
        }
    }
}
