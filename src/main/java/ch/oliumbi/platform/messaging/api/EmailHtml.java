package ch.oliumbi.platform.messaging.api;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Shared inline-styled HTML email primitives and the content Markdown dialect.
 *
 * <p>Mail clients strip document-level CSS, so every style is inline. All
 * dynamic values are escaped here; the Markdown renderer mirrors the web
 * simple-Markdown dialect (single *bold*, _italic_, `code`, safe links,
 * headings, lists, quotes and rules) so the Studio preview and delivered
 * campaign HTML stay equivalent.
 */
public final class EmailHtml {

    private static final String FONT = "-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif";
    private static final String TEXT = "#2b332e";
    private static final String HEADING = "#1f2a24";
    private static final String MUTED = "#66706a";
    private static final String ACCENT = "#2f5d3a";
    private static final String BORDER = "#e5e0d8";
    private static final String BACKGROUND = "#f4f1ea";
    private static final String CARD = "#ffffff";
    private static final String PARAGRAPH_STYLE = "margin:0 0 16px 0;";
    private static final String MUTED_PARAGRAPH_STYLE = "margin:0 0 8px 0;";

    private EmailHtml() {}

    /** One brand-neutral transactional message card. */
    public static String transactional(String brand, String text) {
        return document(
                brand, escape(brand), paragraph(text), mutedParagraph("Diese Nachricht wurde automatisch versendet."));
    }

    /** Full HTML document with an inline-styled card, header and footer. */
    public static String document(String title, String brandHtml, String bodyHtml, String footerHtml) {
        return """
                <!doctype html>
                <html lang="de">
                <head>
                <meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <title>%s</title>
                </head>
                <body style="margin:0;padding:0;background-color:%s;color:%s;font-family:%s;line-height:1.6;">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" border="0" style="width:100%%;background-color:%s;">
                <tr>
                <td align="center" style="padding:24px 12px;">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" border="0"
                style="width:100%%;max-width:600px;background-color:%s;border:1px solid %s;border-radius:10px;">
                <tr><td style="padding:28px 32px 8px 32px;font-size:20px;line-height:1.3;font-weight:700;color:%s;">%s</td></tr>
                <tr><td style="padding:8px 32px 28px 32px;font-size:15px;line-height:1.6;color:%s;">%s</td></tr>
                <tr><td style="padding:16px 32px 24px 32px;border-top:1px solid %s;font-size:13px;line-height:1.5;color:%s;">%s</td></tr>
                </table>
                </td>
                </tr>
                </table>
                </body>
                </html>
                """.formatted(
                        escape(title),
                        BACKGROUND,
                        TEXT,
                        FONT,
                        BACKGROUND,
                        CARD,
                        BORDER,
                        HEADING,
                        brandHtml,
                        TEXT,
                        bodyHtml,
                        BORDER,
                        MUTED,
                        footerHtml);
    }

    public static String brand(String name, String product) {
        if (product == null || product.isBlank()) {
            return escape(name);
        }
        return escape(name) + " <span style=\"font-weight:400;color:" + MUTED + ";\">" + escape(product) + "</span>";
    }

    public static String paragraph(String text) {
        return "<p style=\"" + PARAGRAPH_STYLE + "\">" + escape(text).replace("\n", "<br>") + "</p>";
    }

    public static String mutedParagraph(String text) {
        return "<p style=\"" + MUTED_PARAGRAPH_STYLE + "\">" + escape(text).replace("\n", "<br>") + "</p>";
    }

    public static String linkParagraph(String href, String label) {
        return "<p style=\"" + PARAGRAPH_STYLE + "\">" + link(href, label) + "</p>";
    }

    public static String buttonParagraph(String href, String label) {
        var safeHref = safeLinkHref(href);
        if (safeHref == null) {
            return paragraph(label);
        }
        return "<p style=\"" + PARAGRAPH_STYLE + "\">"
                + "<a href=\""
                + escape(safeHref)
                + "\" style=\"display:inline-block;padding:12px 20px;background-color:"
                + ACCENT
                + ";color:#ffffff;text-decoration:none;border-radius:6px;font-weight:600;\">"
                + escape(label)
                + "</a></p>";
    }

    public static String link(String href, String label) {
        var safeHref = safeLinkHref(href);
        if (safeHref == null) {
            return escape(label);
        }
        return "<a href=\""
                + escape(safeHref)
                + "\" style=\"color:"
                + ACCENT
                + ";text-decoration:underline;\">"
                + escape(label)
                + "</a>";
    }

    /** Render the web simple-Markdown dialect as inline-styled email HTML. */
    public static String markdown(String source) {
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
                blocks.add("<hr style=\"border:0;border-top:1px solid " + BORDER + ";margin:20px 0;\">");
                continue;
            }
            var heading = heading(line);
            if (heading != null) {
                flushParagraph(blocks, paragraphLines);
                flushList(blocks, listItems);
                blocks.add(renderHeading(heading, line.substring(heading.level() + 1)));
                continue;
            }
            if (line.startsWith("- ")) {
                flushParagraph(blocks, paragraphLines);
                listItems.add("<li style=\"margin:0 0 6px 0;\">" + inline(line.substring(2)) + "</li>");
                continue;
            }
            if (line.startsWith("> ")) {
                flushParagraph(blocks, paragraphLines);
                flushList(blocks, listItems);
                blocks.add("<blockquote style=\"margin:0 0 16px 0;padding:8px 14px;border-left:3px solid "
                        + ACCENT
                        + ";color:#4d5852;\">"
                        + inline(line.substring(2))
                        + "</blockquote>");
                continue;
            }
            flushList(blocks, listItems);
            paragraphLines.add(inline(line));
        }
        flushParagraph(blocks, paragraphLines);
        flushList(blocks, listItems);
        return String.join("", blocks);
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

    private static void flushParagraph(List<String> blocks, List<String> lines) {
        if (lines.isEmpty()) {
            return;
        }
        blocks.add("<p style=\"" + PARAGRAPH_STYLE + "\">" + String.join("<br>", lines) + "</p>");
        lines.clear();
    }

    private static void flushList(List<String> blocks, List<String> items) {
        if (items.isEmpty()) {
            return;
        }
        blocks.add("<ul style=\"margin:0 0 16px 0;padding-left:20px;\">" + String.join("", items) + "</ul>");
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

    private static String renderHeading(Heading heading, String content) {
        var size = switch (heading.level()) {
            case 1 -> "24px";
            case 2 -> "20px";
            default -> "17px";
        };
        var tag = "h" + heading.level();
        return "<" + tag + " style=\"margin:24px 0 12px 0;font-size:" + size + ";line-height:1.3;font-weight:700;color:"
                + HEADING + ";\">" + inline(content) + "</" + tag + ">";
    }

    private static String inline(String value) {
        var output = new StringBuilder();
        var cursor = 0;
        var textStart = 0;
        while (cursor < value.length()) {
            var token = inlineToken(value, cursor);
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

    private static InlineToken inlineToken(String value, int start) {
        if (value.startsWith("**", start) || value.startsWith("__", start)) {
            return new InlineToken(value.substring(start, start + 2), start + 2);
        }
        if (value.charAt(start) == '*') {
            return wrappedToken(value, start, "*", "strong");
        }
        if (value.charAt(start) == '_') {
            return wrappedToken(value, start, "_", "em");
        }
        if (value.charAt(start) == '`') {
            return wrappedToken(value, start, "`", "code");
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
        return new InlineToken(
                "<a href=\""
                        + escape(href)
                        + "\" style=\"color:"
                        + ACCENT
                        + ";text-decoration:underline;\">"
                        + escape(label)
                        + "</a>",
                hrefEnd + 1);
    }

    private static InlineToken wrappedToken(String value, int start, String marker, String tag) {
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
                "<code style=\"font-family:ui-monospace,SFMono-Regular,Menlo,Consolas,monospace;font-size:0.95em;background-color:#f1eee8;padding:1px 4px;border-radius:3px;\">"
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
}
