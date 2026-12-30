package ch.oliumbi.platform.messaging.api;

import static org.assertj.core.api.Assertions.assertThat;

import ch.oliumbi.platform.messaging.api.EmailHtml.Site;
import org.junit.jupiter.api.Test;

class EmailHtmlTest {

    @Test
    void transactionalDocumentsUseEachSitesOwnDesign() {
        var studio = EmailHtml.transactional(Site.STUDIO, "Neue Anfrage\nvon Anna");
        assertThat(studio)
                .contains("<!doctype html>")
                .contains("studio")
                .contains(".oliumbi")
                .contains("Benachrichtigung")
                .contains("Automatische Benachrichtigung aus Studio.")
                .contains("#0c0b0a")
                .contains("#f75800")
                .contains("#f6f4f1")
                .contains("Neue Anfrage<br>von Anna");

        var zelglihof = EmailHtml.transactional(Site.ZELGLIHOF, "Reservation");
        assertThat(zelglihof)
                .contains("Zelglihof")
                .contains("M\u00e4genwil")
                .contains("#f2ecdf")
                .contains("#5c6530")
                .contains("#ffffff")
                .contains("Georgia")
                .contains("Automatisch versendet vom Zelglihof");

        var jublawoma = EmailHtml.transactional(Site.JUBLAWOMA, "Zusage");
        assertThat(jublawoma)
                .contains("Jubla WOMA")
                .contains("Wohlenschwil \u2013 M\u00e4genwil")
                .contains("#a93343")
                .contains("#1c1b1a")
                .contains("font-weight:900");

        var unclet = EmailHtml.transactional(Site.UNCLET, "Anfrage");
        assertThat(unclet)
                .contains("Uncle-T")
                .contains("Catering \u00b7 Private Dining \u00b7 M\u00e4genwil")
                .contains("#11110f")
                .contains("#b99a5b")
                .contains("Playfair Display");

        var oliumbi = EmailHtml.transactional(Site.OLIUMBI, "Nachricht");
        assertThat(oliumbi)
                .contains("oliumbi")
                .contains("oliumbi.ch")
                .contains("#0c0b0a")
                .contains("#f75800");
    }

    @Test
    void transactionalEscapesDynamicTextAndNeverEmitsRawHtml() {
        var html = EmailHtml.transactional(Site.UNCLET, "Hallo <script>alert(1)</script>\nZeile zwei");

        assertThat(html)
                .contains("style=\"")
                .contains("&lt;script&gt;alert(1)&lt;/script&gt;")
                .contains("<br>")
                .doesNotContain("<script>");
    }

    @Test
    void markdownRendersThemedSimpleDialectWithInlineStyles() {
        var source = """
                *Frisch* vom Hof mit _Saison_ und `Code`

                - Eier
                - Mehl

                ## Neu im Laden

                [Zum Hofladen](https://example.ch/hofladen)

                > Direkt vom Feld

                ---
                """;

        var zelglihof = EmailHtml.markdown(Site.ZELGLIHOF, source);
        assertThat(zelglihof)
                .contains("<strong>Frisch</strong>")
                .contains("<em>Saison</em>")
                .contains("<code style=\"")
                .contains("<ul style=\"")
                .contains("<li style=\"")
                .contains("<h2 style=\"")
                .contains("font-family:Georgia,'Times New Roman',serif")
                .contains("color:#5c6530")
                .contains("<a href=\"https://example.ch/hofladen\" style=\"")
                .contains("<blockquote style=\"")
                .contains("<hr style=\"")
                .doesNotContain("*Frisch*");

        var studio = EmailHtml.markdown(Site.STUDIO, source);
        assertThat(studio)
                .contains("color:#ff7a3d")
                .contains("font-size:21px")
                .contains("font-weight:600")
                .doesNotContain("color:#5c6530");

        assertThat(EmailHtml.markdown(Site.OLIUMBI, "# Überschrift"))
                .contains("Newsreader")
                .contains("<h1 style=\"");
    }

    @Test
    void markdownEscapesRawHtmlRejectsUnsafeLinksAndKeepsDoubledMarkersLiteral() {
        var html = EmailHtml.markdown(
                Site.ZELGLIHOF,
                "<script>alert(1)</script> [bad](javascript:alert(1)) [ok](https://example.ch/?a=1&b=2) **Frisch**");

        assertThat(html)
                .contains("&lt;script&gt;alert(1)&lt;/script&gt;")
                .doesNotContain("<script>")
                .doesNotContain("href=\"javascript:")
                .contains("<a href=\"https://example.ch/?a=1&amp;b=2\" style=\"")
                .contains("**Frisch**");
    }

    @Test
    void markdownTextProjectsLegacyPlainTextWithoutMarkupMarkers() {
        var source = """
                # Ueberschrift

                *Frisch* vom Hof mit _Saison_ und `Code`
                zweite Zeile

                - Eier
                - Mehl

                [Zum Hofladen](https://example.ch/hofladen)

                > Direkt vom Feld

                ---

                **Literal**
                """;

        assertThat(EmailHtml.markdownText(source)).isEqualTo("""
                        Ueberschrift

                        Frisch vom Hof mit Saison und Code
                        zweite Zeile

                        - Eier
                        - Mehl

                        Zum Hofladen (https://example.ch/hofladen)

                        > Direkt vom Feld

                        ---

                        **Literal**""");
        assertThat(EmailHtml.markdownText("<script>x</script> [bad](javascript:alert(1))"))
                .isEqualTo("<script>x</script> [bad](javascript:alert(1))");
        assertThat(EmailHtml.markdownText("")).isEmpty();
    }

    @Test
    void linksButtonsAndFooterHelpersEscapeLabelsAndAllowOnlySafeTargets() {
        assertThat(EmailHtml.paragraph(Site.STUDIO, "Hofpost")).contains("Hofpost");
        assertThat(EmailHtml.link(Site.ZELGLIHOF, "//evil.example", "Bad")).isEqualTo("Bad");
        assertThat(EmailHtml.link(Site.ZELGLIHOF, "/newsletter/unsubscribe/token", "Abbestellen"))
                .contains("href=\"/newsletter/unsubscribe/token\"")
                .contains("color:#5c6530");
        assertThat(EmailHtml.buttonParagraph(Site.STUDIO, "javascript:alert(1)", "Bad"))
                .doesNotContain("href=")
                .contains("Bad");
        assertThat(EmailHtml.buttonParagraph(Site.JUBLAWOMA, "https://example.ch", "Jetzt helfen"))
                .contains("background-color:#a93343")
                .contains("border-radius:999px");
        assertThat(EmailHtml.footerStrong(Site.JUBLAWOMA, "Intern")).contains("color:#f4f1ed");
    }

    @Test
    void pageHeaderAndFooterUseTheRequestedSiteIdentity() {
        var newsletter = EmailHtml.page(
                Site.ZELGLIHOF,
                "Hofpost",
                "Hofpost",
                EmailHtml.markdown(Site.ZELGLIHOF, "*Frisch* vom Hof"),
                EmailHtml.footerLinkParagraph(Site.ZELGLIHOF, "/newsletter/unsubscribe/token", "Abmelden"));
        assertThat(newsletter)
                .contains("Zelglihof")
                .contains("Hofpost")
                .contains("background:#f2ecdf")
                .contains("background:#ffffff")
                .contains("border-radius:12px")
                .contains("<strong>Frisch</strong>")
                .contains("href=\"/newsletter/unsubscribe/token\"");

        var studio = EmailHtml.page(
                Site.STUDIO,
                null,
                "Benachrichtigung",
                EmailHtml.paragraph(Site.STUDIO, "Neue Anfrage"),
                EmailHtml.footerParagraph(Site.STUDIO, "Automatische Benachrichtigung"));
        assertThat(studio)
                .contains("studio")
                .contains(".oliumbi")
                .contains("Benachrichtigung")
                .contains("Automatische Benachrichtigung")
                .contains("background:#0c0b0a")
                .doesNotContain("Zelglihof");
    }
}
