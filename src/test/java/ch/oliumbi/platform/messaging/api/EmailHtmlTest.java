package ch.oliumbi.platform.messaging.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class EmailHtmlTest {

    @Test
    void transactionalDocumentUsesInlineStylesAndEscapesContent() {
        var html = EmailHtml.transactional("Uncle-T", "Hallo <script>alert(1)</script>\nZeile zwei");

        assertThat(html)
                .contains("<!doctype html>")
                .contains("style=\"")
                .contains("&lt;script&gt;alert(1)&lt;/script&gt;")
                .contains("<br>")
                .doesNotContain("<script>");
    }

    @Test
    void markdownRendersSimpleDialectWithInlineStyles() {
        var html = EmailHtml.markdown("""
                *Frisch* vom Hof mit _Saison_ und `Code`

                - Eier
                - Mehl

                ## Neu im Laden

                [Zum Hofladen](https://example.ch/hofladen)

                > Direkt vom Feld

                ---
                """);

        assertThat(html)
                .contains("<strong>Frisch</strong>")
                .contains("<em>Saison</em>")
                .contains("<code style=\"")
                .contains("<ul style=\"")
                .contains("<li style=\"")
                .contains("<h2 style=\"")
                .contains("<a href=\"https://example.ch/hofladen\" style=\"")
                .contains("<blockquote style=\"")
                .contains("<hr style=\"")
                .doesNotContain("*Frisch*");
    }

    @Test
    void markdownEscapesRawHtmlRejectsUnsafeLinksAndKeepsDoubledMarkersLiteral() {
        var html = EmailHtml.markdown(
                "<script>alert(1)</script> [bad](javascript:alert(1)) [ok](https://example.ch/?a=1&b=2) **Frisch**");

        assertThat(html)
                .contains("&lt;script&gt;alert(1)&lt;/script&gt;")
                .doesNotContain("<script>")
                .doesNotContain("href=\"javascript:")
                .contains("<a href=\"https://example.ch/?a=1&amp;b=2\" style=\"")
                .contains("**Frisch**");
    }

    @Test
    void brandAndLinksEscapeLabelsAndAllowOnlySafeTargets() {
        assertThat(EmailHtml.brand("Zelglihof", "Hofpost"))
                .contains("Zelglihof")
                .contains("Hofpost");
        assertThat(EmailHtml.link("//evil.example", "Bad")).isEqualTo("Bad");
        assertThat(EmailHtml.link("/newsletter/unsubscribe/token", "Abbestellen"))
                .contains("href=\"/newsletter/unsubscribe/token\"");
    }
}
