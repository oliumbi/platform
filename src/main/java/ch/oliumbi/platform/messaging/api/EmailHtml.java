package ch.oliumbi.platform.messaging.api;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Shared inline-styled HTML email primitives and the content Markdown dialect.
 *
 * <p>Mail clients strip document-level CSS, so every style is inline. Each
 * site has its own palette, typography, header and footer: public site mail
 * uses that site's identity, while operational notifications sent from Studio
 * use the Studio identity. All dynamic values are escaped here; the Markdown
 * renderer mirrors the web simple-Markdown dialect (single *bold*, _italic_,
 * `code`, safe links, headings, lists, quotes and rules) so the Studio preview
 * and delivered campaign HTML stay equivalent.
 */
public final class EmailHtml {

    /** The brand whose email design applies to a message. */
    public enum Site {
        STUDIO,
        ZELGLIHOF,
        JUBLAWOMA,
        UNCLET,
        OLIUMBI
    }

    private static final String SYSTEM_SANS = "-apple-system,BlinkMacSystemFont,'Segoe UI',Arial,sans-serif";
    private static final String GEIST = "'Geist',-apple-system,BlinkMacSystemFont,'Segoe UI',Arial,sans-serif";
    private static final String GEORGIA = "Georgia,'Times New Roman',serif";
    private static final String MONO = "'Geist Mono',ui-monospace,SFMono-Regular,Menlo,Consolas,monospace";

    private record Colors(
            String page,
            String card,
            String cardBorder,
            String text,
            String muted,
            String heading,
            String accent,
            String accentFg,
            String link,
            String divider,
            String footerBackground,
            String footerText) {}

    private record Theme(Colors colors, String radius, String bodyFont, String headingFont, String monoFont) {}

    private EmailHtml() {}

    private static Theme theme(Site site) {
        return switch (site) {
            case STUDIO ->
                new Theme(
                        new Colors(
                                "#0c0b0a", "#12110f", "#2b2926", "#f6f4f1", "#a6a29c", "#f6f4f1", "#f75800", "#0c0b0a",
                                "#ff7a3d", "#262422", "#12110f", "#a6a29c"),
                        "4px",
                        GEIST,
                        GEIST,
                        MONO);
            case ZELGLIHOF ->
                new Theme(
                        new Colors(
                                "#f2ecdf", "#ffffff", "#ded6c7", "#1d291f", "#5f6255", "#1d291f", "#5c6530", "#ffffff",
                                "#5c6530", "#ded6c7", "#ffffff", "#5f6255"),
                        "12px",
                        "Arial,Helvetica,sans-serif",
                        GEORGIA,
                        MONO);
            case JUBLAWOMA ->
                new Theme(
                        new Colors(
                                "#f4f1ed", "#ffffff", "#e4dfd9", "#1c1b1a", "#57534e", "#1c1b1a", "#a93343", "#ffffff",
                                "#a93343", "#e4dfd9", "#1c1b1a", "#f4f1ed"),
                        "16px",
                        SYSTEM_SANS,
                        SYSTEM_SANS,
                        MONO);
            case UNCLET ->
                new Theme(
                        new Colors(
                                "#11110f", "#1a1a17", "#2e2c27", "#f2eee5", "#aaa69d", "#f2eee5", "#b99a5b", "#11110f",
                                "#d8bd84", "#2e2c27", "#1a1a17", "#aaa69d"),
                        "0px",
                        SYSTEM_SANS,
                        "'Playfair Display',Georgia,'Times New Roman',serif",
                        MONO);
            case OLIUMBI ->
                new Theme(
                        new Colors(
                                "#0c0b0a", "#12110f", "#2b2926", "#f6f4f1", "#a6a29c", "#f6f4f1", "#f75800", "#0c0b0a",
                                "#ff7a3d", "#262422", "#12110f", "#a6a29c"),
                        "4px",
                        GEIST,
                        "'Newsreader',Georgia,'Times New Roman',serif",
                        MONO);
        };
    }

    /** One themed transactional message. */
    public static String transactional(Site site, String text) {
        return page(site, null, title(site), paragraph(site, text), footerParagraph(site, transactionalFooter(site)));
    }

    /** Full HTML document using the site's header, body and footer design. */
    public static String page(Site site, String product, String title, String bodyHtml, String footerHtml) {
        var theme = theme(site);
        var colors = theme.colors();
        var bodySize = site == Site.ZELGLIHOF ? "16px" : "15px";
        return """
                <!doctype html>
                <html lang="de">
                <head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>%s</title></head>
                <body style="margin:0;padding:0;background:%s;color:%s;font-family:%s;line-height:1.6;">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" border="0" style="width:100%%;background:%s;">
                <tr><td align="center" style="padding:24px 12px;">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" border="0"
                style="width:100%%;max-width:600px;background:%s;border:1px solid %s;border-radius:%s;overflow:hidden;">
                %s
                <tr><td style="padding:28px;font-family:%s;font-size:%s;line-height:1.65;color:%s;">%s</td></tr>
                %s
                </table>
                </td></tr>
                </table>
                </body>
                </html>
                """.formatted(
                        escape(title),
                        colors.page(),
                        colors.text(),
                        theme.bodyFont(),
                        colors.page(),
                        colors.card(),
                        colors.cardBorder(),
                        theme.radius(),
                        headerRow(site, product),
                        theme.bodyFont(),
                        bodySize,
                        colors.text(),
                        bodyHtml,
                        footerRow(site, footerHtml));
    }

    public static String paragraph(Site site, String text) {
        return "<p style=\"margin:0 0 16px;\">" + escape(text).replace("\n", "<br>") + "</p>";
    }

    public static String link(Site site, String href, String label) {
        var safeHref = safeLinkHref(href);
        if (safeHref == null) {
            return escape(label);
        }
        var colors = theme(site).colors();
        return "<a href=\""
                + escape(safeHref)
                + "\" style=\"color:"
                + colors.link()
                + ";"
                + linkWeight(site)
                + "text-decoration:underline;\">"
                + escape(label)
                + "</a>";
    }

    public static String linkParagraph(Site site, String href, String label) {
        return "<p style=\"margin:0 0 16px;\">" + link(site, href, label) + "</p>";
    }

    public static String buttonParagraph(Site site, String href, String label) {
        var safeHref = safeLinkHref(href);
        if (safeHref == null) {
            return paragraph(site, label);
        }
        var colors = theme(site).colors();
        return "<p style=\"margin:0 0 16px;\"><a href=\""
                + escape(safeHref)
                + "\" style=\"display:inline-block;padding:"
                + buttonPadding(site)
                + ";background-color:"
                + colors.accent()
                + ";color:"
                + colors.accentFg()
                + ";text-decoration:none;border-radius:"
                + buttonRadius(site)
                + ";"
                + buttonType(site)
                + "\">"
                + escape(label)
                + "</a></p>";
    }

    public static String footerParagraph(Site site, String text) {
        return "<p style=\"margin:0 0 6px;\">" + escape(text).replace("\n", "<br>") + "</p>";
    }

    public static String footerStrong(Site site, String text) {
        return "<p style=\"margin:0 0 6px;font-weight:700;color:"
                + footerHeadingColor(site)
                + ";\">"
                + escape(text).replace("\n", "<br>")
                + "</p>";
    }

    public static String footerAccent(Site site, String text) {
        return "<p style=\"margin:0 0 6px;color:"
                + footerLinkColor(site)
                + ";\">"
                + escape(text).replace("\n", "<br>")
                + "</p>";
    }

    public static String footerLink(Site site, String href, String label) {
        var safeHref = safeLinkHref(href);
        if (safeHref == null) {
            return escape(label);
        }
        return "<a href=\""
                + escape(safeHref)
                + "\" style=\"color:"
                + footerLinkColor(site)
                + ";text-decoration:underline;\">"
                + escape(label)
                + "</a>";
    }

    public static String footerLinkParagraph(Site site, String href, String label) {
        return "<p style=\"margin:8px 0 0;\">" + footerLink(site, href, label) + "</p>";
    }

    /** Render the web simple-Markdown dialect as inline-styled, site-themed email HTML. */
    public static String markdown(Site site, String source) {
        if (source == null || source.isBlank()) {
            return "";
        }
        var blocks = new ArrayList<String>();
        var paragraphLines = new ArrayList<String>();
        var listItems = new ArrayList<String>();
        var lines = source.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        for (var rawLine : lines) {
            var line = rawLine.stripTrailing();
            if (line.isBlank()) {
                flushParagraph(blocks, paragraphLines);
                continue;
            }
            if (line.trim().equals("---")) {
                flushParagraph(blocks, paragraphLines);
                flushList(blocks, listItems);
                blocks.add("<hr style=\"margin:24px 0;border:0;border-top:1px solid "
                        + theme(site).colors().divider()
                        + ";\">");
                continue;
            }
            var heading = heading(line);
            if (heading != null) {
                flushParagraph(blocks, paragraphLines);
                flushList(blocks, listItems);
                blocks.add(renderHeading(site, heading, line.substring(heading.level() + 1)));
                continue;
            }
            if (line.startsWith("- ")) {
                flushParagraph(blocks, paragraphLines);
                listItems.add("<li style=\"margin:0 0 6px;\">" + inline(site, line.substring(2)) + "</li>");
                continue;
            }
            if (line.startsWith("> ")) {
                flushParagraph(blocks, paragraphLines);
                flushList(blocks, listItems);
                var colors = theme(site).colors();
                blocks.add("<blockquote style=\"margin:0 0 16px;border-left:3px solid "
                        + colors.accent()
                        + ";padding-left:14px;color:"
                        + colors.muted()
                        + ";font-style:italic;\">"
                        + inline(site, line.substring(2))
                        + "</blockquote>");
                continue;
            }
            flushList(blocks, listItems);
            paragraphLines.add(inline(site, line));
        }
        flushParagraph(blocks, paragraphLines);
        flushList(blocks, listItems);
        return String.join("", blocks);
    }

    /** Plain-text projection of the same simple-Markdown dialect (legacy bodyText). */
    public static String markdownText(String source) {
        if (source == null || source.isBlank()) {
            return "";
        }
        var blocks = new ArrayList<String>();
        var paragraphLines = new ArrayList<String>();
        var listLines = new ArrayList<String>();
        var lines = source.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        for (var rawLine : lines) {
            var line = rawLine.stripTrailing();
            if (line.isBlank()) {
                flushTextParagraph(blocks, paragraphLines);
                continue;
            }
            if (line.trim().equals("---")) {
                flushTextParagraph(blocks, paragraphLines);
                flushTextList(blocks, listLines);
                blocks.add("---");
                continue;
            }
            var heading = heading(line);
            if (heading != null) {
                flushTextParagraph(blocks, paragraphLines);
                flushTextList(blocks, listLines);
                blocks.add(inlineText(line.substring(heading.level() + 1)));
                continue;
            }
            if (line.startsWith("- ")) {
                flushTextParagraph(blocks, paragraphLines);
                listLines.add("- " + inlineText(line.substring(2)));
                continue;
            }
            if (line.startsWith("> ")) {
                flushTextParagraph(blocks, paragraphLines);
                flushTextList(blocks, listLines);
                blocks.add("> " + inlineText(line.substring(2)));
                continue;
            }
            flushTextList(blocks, listLines);
            paragraphLines.add(inlineText(line));
        }
        flushTextParagraph(blocks, paragraphLines);
        flushTextList(blocks, listLines);
        return String.join("\n\n", blocks);
    }

    public static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#039;");
    }

    private static String title(Site site) {
        return switch (site) {
            case STUDIO -> "studio.oliumbi";
            case ZELGLIHOF -> "Zelglihof";
            case JUBLAWOMA -> "Jubla WOMA";
            case UNCLET -> "Uncle-T";
            case OLIUMBI -> "oliumbi";
        };
    }

    private static String transactionalFooter(Site site) {
        return switch (site) {
            case STUDIO -> "Automatische Benachrichtigung aus Studio.";
            case ZELGLIHOF ->
                "Automatisch versendet vom Zelglihof \u00b7 Familienbetrieb Habegger, 5506 M\u00e4genwil.";
            case JUBLAWOMA -> "Automatisch versendet von Jubla WOMA \u00b7 Wohlenschwil \u2013 M\u00e4genwil.";
            case UNCLET -> "Automatisch versendet von Uncle-T \u00b7 M\u00e4genwil, Aargau.";
            case OLIUMBI -> "Automatisch versendet von oliumbi.ch.";
        };
    }

    private static String headerRow(Site site, String product) {
        var theme = theme(site);
        var colors = theme.colors();
        return switch (site) {
            case ZELGLIHOF ->
                "<tr><td style=\"padding:20px 28px;border-bottom:1px solid "
                        + colors.divider()
                        + ";background:"
                        + colors.card()
                        + ";font-family:"
                        + theme.headingFont()
                        + ";font-size:20px;font-weight:700;color:"
                        + colors.heading()
                        + ";\">Zelglihof<span style=\"font-family:"
                        + theme.bodyFont()
                        + ";font-size:11px;font-weight:700;letter-spacing:0.14em;text-transform:uppercase;color:"
                        + colors.accent()
                        + ";padding-left:10px;\">"
                        + escape(label(product, "M\u00e4genwil"))
                        + "</span></td></tr>";
            case JUBLAWOMA -> {
                var subtitle = "Wohlenschwil \u2013 M\u00e4genwil";
                if (product != null && !product.isBlank()) {
                    subtitle = subtitle + " \u00b7 " + product.trim();
                }
                yield "<tr><td style=\"padding:0;background:"
                        + colors.card()
                        + ";\"><table role=\"presentation\" width=\"100%%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\">"
                        + "<tr><td style=\"height:5px;background:"
                        + colors.accent()
                        + ";font-size:0;line-height:0;\">&nbsp;</td></tr></table></td></tr>"
                        + "<tr><td style=\"padding:20px 28px;border-bottom:1px solid "
                        + colors.divider()
                        + ";background:"
                        + colors.card()
                        + ";\"><table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\"><tr>"
                        + "<td style=\"padding-right:12px;vertical-align:middle;\"><span style=\"display:inline-block;width:38px;height:38px;border-radius:50%;background:"
                        + colors.accent()
                        + ";color:"
                        + colors.accentFg()
                        + ";font-family:"
                        + theme.bodyFont()
                        + ";font-size:13px;font-weight:900;line-height:38px;text-align:center;\">JW</span></td>"
                        + "<td style=\"vertical-align:middle;font-family:"
                        + theme.bodyFont()
                        + ";\"><span style=\"display:block;font-size:20px;font-weight:900;letter-spacing:-0.03em;line-height:1.1;color:"
                        + colors.heading()
                        + ";\">Jubla WOMA</span><span style=\"display:block;padding-top:3px;font-size:10px;font-weight:700;letter-spacing:0.12em;text-transform:uppercase;color:"
                        + colors.muted()
                        + ";\">"
                        + escape(subtitle)
                        + "</span></td></tr></table></td></tr>";
            }
            case UNCLET ->
                "<tr><td style=\"padding:26px 28px;border-bottom:1px solid "
                        + colors.divider()
                        + ";background:"
                        + colors.card()
                        + ";\"><div style=\"font-family:"
                        + theme.headingFont()
                        + ";font-size:28px;font-weight:500;letter-spacing:-0.02em;line-height:1.1;color:"
                        + colors.heading()
                        + ";\">Uncle-T</div><div style=\"padding-top:8px;font-family:"
                        + theme.monoFont()
                        + ";font-size:10px;font-weight:600;letter-spacing:0.18em;text-transform:uppercase;color:"
                        + colors.accent()
                        + ";\">"
                        + escape(label(product, "Catering \u00b7 Private Dining \u00b7 M\u00e4genwil"))
                        + "</div></td></tr>";
            case STUDIO ->
                "<tr><td style=\"padding:22px 28px;border-bottom:1px solid "
                        + colors.divider()
                        + ";background:"
                        + colors.card()
                        + ";\"><table role=\"presentation\" width=\"100%%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\"><tr>"
                        + "<td style=\"vertical-align:middle;\">"
                        + mark(colors.text(), colors.accent())
                        + "<span style=\"padding-left:12px;font-family:"
                        + theme.bodyFont()
                        + ";font-size:19px;letter-spacing:-0.02em;vertical-align:middle;\"><span style=\"font-weight:600;color:"
                        + colors.text()
                        + ";\">studio</span><span style=\"font-family:"
                        + theme.monoFont()
                        + ";font-size:15px;color:"
                        + colors.muted()
                        + ";\">.oliumbi</span></span></td>"
                        + "<td align=\"right\" style=\"vertical-align:middle;font-family:"
                        + theme.monoFont()
                        + ";font-size:10px;font-weight:500;letter-spacing:0.14em;text-transform:uppercase;color:"
                        + colors.muted()
                        + ";\">"
                        + escape(label(product, "Benachrichtigung"))
                        + "</td></tr></table></td></tr>";
            case OLIUMBI ->
                "<tr><td style=\"padding:22px 28px;border-bottom:1px solid "
                        + colors.divider()
                        + ";background:"
                        + colors.card()
                        + ";\"><table role=\"presentation\" width=\"100%%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\"><tr>"
                        + "<td style=\"vertical-align:middle;\">"
                        + mark(colors.text(), colors.accent())
                        + "<span style=\"padding-left:12px;font-family:"
                        + theme.bodyFont()
                        + ";font-size:22px;font-weight:600;letter-spacing:-0.03em;vertical-align:middle;color:"
                        + colors.text()
                        + ";\">oliumbi</span></td>"
                        + "<td align=\"right\" style=\"vertical-align:middle;font-family:"
                        + theme.monoFont()
                        + ";font-size:10px;font-weight:500;letter-spacing:0.14em;text-transform:uppercase;color:"
                        + colors.muted()
                        + ";\">"
                        + escape(label(product, "oliumbi.ch"))
                        + "</td></tr></table></td></tr>";
        };
    }

    private static String footerRow(Site site, String footerHtml) {
        var theme = theme(site);
        var colors = theme.colors();
        var border = site == Site.JUBLAWOMA ? colors.footerBackground() : colors.divider();
        return "<tr><td style=\"padding:20px 28px;border-top:1px solid "
                + border
                + ";background:"
                + colors.footerBackground()
                + ";font-family:"
                + theme.bodyFont()
                + ";font-size:12px;line-height:1.6;color:"
                + colors.footerText()
                + ";\">"
                + footerHtml
                + "</td></tr>";
    }

    private static String mark(String tile, String signal) {
        return "<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" style=\"display:inline-table;vertical-align:middle;\">"
                + "<tr><td style=\"width:10px;height:10px;background:"
                + tile
                + ";border-radius:1px;font-size:0;line-height:0;\">&nbsp;</td>"
                + "<td style=\"width:3px;font-size:0;line-height:0;\">&nbsp;</td>"
                + "<td style=\"width:10px;height:10px;background:"
                + tile
                + ";border-radius:1px;font-size:0;line-height:0;\">&nbsp;</td></tr>"
                + "<tr><td colspan=\"3\" style=\"height:3px;font-size:0;line-height:0;\">&nbsp;</td></tr>"
                + "<tr><td style=\"width:10px;height:10px;background:"
                + tile
                + ";border-radius:1px;font-size:0;line-height:0;\">&nbsp;</td>"
                + "<td style=\"font-size:0;line-height:0;\">&nbsp;</td>"
                + "<td style=\"width:10px;height:10px;background:"
                + signal
                + ";border-radius:1px;font-size:0;line-height:0;\">&nbsp;</td></tr>"
                + "</table>";
    }

    private static String label(String product, String fallback) {
        return product == null || product.isBlank() ? fallback : product.trim();
    }

    private static String linkWeight(Site site) {
        return switch (site) {
            case ZELGLIHOF, JUBLAWOMA -> "font-weight:700;";
            default -> "";
        };
    }

    private static String buttonPadding(Site site) {
        return site == Site.STUDIO || site == Site.OLIUMBI ? "12px 20px" : "13px 22px";
    }

    private static String buttonRadius(Site site) {
        return switch (site) {
            case ZELGLIHOF, JUBLAWOMA -> "999px";
            case UNCLET -> "0px";
            case STUDIO, OLIUMBI -> "4px";
        };
    }

    private static String buttonType(Site site) {
        return switch (site) {
            case UNCLET ->
                "font-family:"
                        + theme(site).monoFont()
                        + ";font-size:11px;font-weight:700;letter-spacing:0.14em;text-transform:uppercase;";
            case STUDIO, OLIUMBI -> "font-family:" + theme(site).bodyFont() + ";font-size:14px;font-weight:600;";
            case ZELGLIHOF, JUBLAWOMA -> "font-family:" + theme(site).bodyFont() + ";font-size:14px;font-weight:700;";
        };
    }

    private static String footerHeadingColor(Site site) {
        return site == Site.JUBLAWOMA
                ? theme(site).colors().footerText()
                : theme(site).colors().heading();
    }

    private static String footerLinkColor(Site site) {
        return switch (site) {
            case JUBLAWOMA -> "#f0b4bd";
            case UNCLET -> "#d8bd84";
            case STUDIO, OLIUMBI -> theme(site).colors().link();
            case ZELGLIHOF -> theme(site).colors().accent();
        };
    }

    private static void flushParagraph(List<String> blocks, List<String> lines) {
        if (lines.isEmpty()) {
            return;
        }
        blocks.add("<p style=\"margin:0 0 16px;\">" + String.join("<br>", lines) + "</p>");
        lines.clear();
    }

    private static void flushList(List<String> blocks, List<String> items) {
        if (items.isEmpty()) {
            return;
        }
        blocks.add("<ul style=\"margin:0 0 16px;padding-left:22px;\">" + String.join("", items) + "</ul>");
        items.clear();
    }

    private static void flushTextParagraph(List<String> blocks, List<String> lines) {
        if (lines.isEmpty()) {
            return;
        }
        blocks.add(String.join("\n", lines));
        lines.clear();
    }

    private static void flushTextList(List<String> blocks, List<String> items) {
        if (items.isEmpty()) {
            return;
        }
        blocks.add(String.join("\n", items));
        items.clear();
    }

    private static Heading heading(String line) {
        var level = 0;
        while (level < 3 && level < line.length() && line.charAt(level) == '#') {
            level += 1;
        }
        if (level == 0 || level >= line.length() || line.charAt(level) != ' ') {
            return null;
        }
        return new Heading(level);
    }

    private static String renderHeading(Site site, Heading heading, String content) {
        var theme = theme(site);
        var colors = theme.colors();
        var tag = "h" + heading.level();
        var size = switch (heading.level()) {
            case 1 -> site == Site.ZELGLIHOF || site == Site.JUBLAWOMA || site == Site.UNCLET ? "30px" : "26px";
            case 2 -> site == Site.ZELGLIHOF || site == Site.JUBLAWOMA || site == Site.UNCLET ? "24px" : "21px";
            default -> site == Site.ZELGLIHOF || site == Site.JUBLAWOMA || site == Site.UNCLET ? "20px" : "18px";
        };
        var weight = switch (site) {
            case JUBLAWOMA -> "900";
            case UNCLET -> "500";
            case ZELGLIHOF -> "700";
            case STUDIO, OLIUMBI -> "600";
        };
        var spacing = switch (site) {
            case JUBLAWOMA -> "-0.03em";
            case UNCLET, STUDIO, OLIUMBI -> "-0.02em";
            case ZELGLIHOF -> "normal";
        };
        return "<"
                + tag
                + " style=\"margin:0 0 14px;font-family:"
                + theme.headingFont()
                + ";font-size:"
                + size
                + ";font-weight:"
                + weight
                + ";line-height:1.2;letter-spacing:"
                + spacing
                + ";color:"
                + colors.heading()
                + ";\">"
                + inline(site, content)
                + "</"
                + tag
                + ">";
    }

    private static String inline(Site site, String value) {
        var output = new StringBuilder();
        var cursor = 0;
        var textStart = 0;
        while (cursor < value.length()) {
            var token = inlineToken(site, value, cursor);
            if (token == null) {
                cursor += 1;
                continue;
            }
            if (cursor > textStart) {
                output.append(escape(value.substring(textStart, cursor)));
            }
            output.append(token.html());
            cursor = token.end();
            textStart = cursor;
        }
        if (value.length() > textStart) {
            output.append(escape(value.substring(textStart)));
        }
        return output.toString();
    }

    private static String inlineText(String value) {
        var output = new StringBuilder();
        var cursor = 0;
        var textStart = 0;
        while (cursor < value.length()) {
            var token = inlineTextToken(value, cursor);
            if (token == null) {
                cursor += 1;
                continue;
            }
            if (cursor > textStart) {
                output.append(value, textStart, cursor);
            }
            output.append(token.text());
            cursor = token.end();
            textStart = cursor;
        }
        if (value.length() > textStart) {
            output.append(value.substring(textStart));
        }
        return output.toString();
    }

    private static TextToken inlineTextToken(String value, int start) {
        if (value.startsWith("**", start) || value.startsWith("__", start)) {
            return new TextToken(value.substring(start, start + 2), start + 2);
        }
        if (value.charAt(start) == '*') {
            return wrappedTextToken(value, start, "*");
        }
        if (value.charAt(start) == '_') {
            return wrappedTextToken(value, start, "_");
        }
        if (value.charAt(start) == '`') {
            return wrappedTextToken(value, start, "`");
        }
        if (value.charAt(start) != '[') {
            return null;
        }
        var labelEnd = value.indexOf("](", start + 1);
        if (labelEnd < 0) {
            return null;
        }
        var hrefEnd = value.indexOf(')', labelEnd + 2);
        if (hrefEnd < 0) {
            return null;
        }
        var href = safeLinkHref(value.substring(labelEnd + 2, hrefEnd));
        if (href == null) {
            return null;
        }
        var label = value.substring(start + 1, labelEnd);
        return new TextToken(label + " (" + href + ")", hrefEnd + 1);
    }

    private static TextToken wrappedTextToken(String value, int start, String marker) {
        var contentStart = start + 1;
        var end = value.indexOf(marker, contentStart);
        if (end <= contentStart) {
            return null;
        }
        return new TextToken(value.substring(contentStart, end), end + 1);
    }

    private static InlineToken inlineToken(Site site, String value, int start) {
        if (value.startsWith("**", start) || value.startsWith("__", start)) {
            return new InlineToken(value.substring(start, start + 2), start + 2);
        }
        if (value.charAt(start) == '*') {
            return wrappedToken(site, value, start, "*", "strong");
        }
        if (value.charAt(start) == '_') {
            return wrappedToken(site, value, start, "_", "em");
        }
        if (value.charAt(start) == '`') {
            return wrappedToken(site, value, start, "`", "code");
        }
        if (value.charAt(start) != '[') {
            return null;
        }
        var labelEnd = value.indexOf("](", start + 1);
        if (labelEnd < 0) {
            return null;
        }
        var hrefEnd = value.indexOf(')', labelEnd + 2);
        if (hrefEnd < 0) {
            return null;
        }
        var href = safeLinkHref(value.substring(labelEnd + 2, hrefEnd));
        if (href == null) {
            return null;
        }
        var label = value.substring(start + 1, labelEnd);
        return new InlineToken(link(site, href, label), hrefEnd + 1);
    }

    private static InlineToken wrappedToken(Site site, String value, int start, String marker, String tag) {
        var contentStart = start + 1;
        var end = value.indexOf(marker, contentStart);
        if (end <= contentStart) {
            return null;
        }
        var content = escape(value.substring(contentStart, end));
        var html = switch (tag) {
            case "strong" -> "<strong>" + content + "</strong>";
            case "em" -> "<em>" + content + "</em>";
            case "code" ->
                "<code style=\"font-family:"
                        + theme(site).monoFont()
                        + ";background:"
                        + theme(site).colors().page()
                        + ";border-radius:4px;padding:1px 4px;\">"
                        + content
                        + "</code>";
            default -> content;
        };
        return new InlineToken(html, end + 1);
    }

    private static String safeLinkHref(String value) {
        if (value == null) {
            return null;
        }
        var href = value.trim();
        if (href.isEmpty()) {
            return null;
        }
        for (var index = 0; index < href.length(); index++) {
            var character = href.charAt(index);
            var code = href.codePointAt(index);
            if (code <= 32 || code == 127 || character == '\\') {
                return null;
            }
        }
        if (href.startsWith("#")) {
            return href;
        }
        if (href.startsWith("/") && !href.startsWith("//")) {
            return href;
        }
        try {
            var scheme = new URI(href).getScheme();
            if (scheme == null) {
                return null;
            }
            var normalized = scheme.toLowerCase(Locale.ROOT);
            if ("https".equals(normalized) || "http".equals(normalized) || "mailto".equals(normalized)) {
                return href;
            }
        } catch (URISyntaxException exception) {
            return null;
        }
        return null;
    }

    private record Heading(int level) {}

    private record InlineToken(String html, int end) {}

    private record TextToken(String text, int end) {}
}
