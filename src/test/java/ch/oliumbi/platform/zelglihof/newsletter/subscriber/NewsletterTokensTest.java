package ch.oliumbi.platform.zelglihof.newsletter.subscriber;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class NewsletterTokensTest {

    @Test
    void tokensAreUrlSafeAndHashesAreStable() {
        var first = NewsletterTokens.newToken();
        var second = NewsletterTokens.newToken();

        assertThat(first).matches("[A-Za-z0-9_-]{43}");
        assertThat(second).matches("[A-Za-z0-9_-]{43}");
        assertThat(second).isNotEqualTo(first);
        assertThat(NewsletterTokens.hash("token")).matches("[0-9a-f]{64}");
        assertThat(NewsletterTokens.hash("token")).isEqualTo(NewsletterTokens.hash("token"));
        assertThat(NewsletterTokens.hash("other")).isNotEqualTo(NewsletterTokens.hash("token"));
        assertThat(NewsletterTokens.hash("")).matches("[0-9a-f]{64}");
    }

    @Test
    void timingConstantsStayAtDocumentedValues() {
        assertThat(NewsletterTokens.RESEND_DELAY_MS).isEqualTo(5L * 60L * 1000L);
        assertThat(NewsletterTokens.CONFIRMATION_LIFETIME_MS).isEqualTo(48L * 60L * 60L * 1000L);
    }
}
