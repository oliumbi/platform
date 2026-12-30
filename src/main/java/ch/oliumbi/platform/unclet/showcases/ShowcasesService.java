package ch.oliumbi.platform.unclet.showcases;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.shared.studio.DatabaseClock;
import ch.oliumbi.platform.shared.studio.StudioSupport;
import ch.oliumbi.platform.shared.web.ApiException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ShowcasesService {

    private static final int PAGE_SIZE = 30;
    private static final int EXCERPT_LENGTH = 240;
    private static final int EXCERPT_SOURCE_LIMIT = 800;

    private final ShowcaseRepository showcases;
    private final ShowcaseImageRepository images;
    private final AssetsService assets;
    private final DatabaseClock clock;

    public ShowcasesService(
            ShowcaseRepository showcases, ShowcaseImageRepository images, AssetsService assets, DatabaseClock clock) {
        this.showcases = showcases;
        this.images = images;
        this.assets = assets;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ShowcasesResponse page(int page) {
        if (page < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", "page must not be negative");
        }
        var result = showcases.findPublishedExcerpts(
                clock.currentDate(),
                PageRequest.of(
                        page,
                        PAGE_SIZE,
                        Sort.by(Sort.Order.desc("publishedOn"), Sort.Order.desc("createdAt"), Sort.Order.asc("id"))));
        var imageMap = assets.publicImages(result.getContent().stream()
                .map(ShowcaseRepository.ShowcaseExcerptProjection::getImageId)
                .filter(Objects::nonNull)
                .toList());
        return new ShowcasesResponse(
                result.getContent().stream()
                        .map(showcase -> new ShowcaseSummary(
                                showcase.getId().toString(),
                                showcase.getSlug(),
                                showcase.getTitle(),
                                excerpt(showcase.getBodyExcerpt()),
                                showcase.getLocation(),
                                showcase.getGuestCount(),
                                assets.find(imageMap, showcase.getImageId())))
                        .toList(),
                result.hasNext() ? result.getNumber() + 1 : null);
    }

    @Transactional(readOnly = true)
    public ShowcaseDetail detail(String slug) {
        var showcase = showcases
                .findBySlugAndPublishedTrueAndPublishedOnLessThanEqual(slug, clock.currentDate())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "resource.not_found", "Showcase not found"));
        var rows = images.findByIdShowcaseIdOrderByCreatedAtAscIdImageIdAsc(showcase.getId());
        var candidateIds = new ArrayList<java.util.UUID>();
        if (showcase.getImageId() != null) {
            candidateIds.add(showcase.getImageId());
        }
        rows.forEach(row -> candidateIds.add(row.getId().getImageId()));
        var publicImages = assets.publicImages(candidateIds);
        var gallery = rows.stream()
                .filter(image -> !image.getId().getImageId().equals(showcase.getImageId()))
                .filter(image -> publicImages.containsKey(image.getId().getImageId()))
                .map(image -> new ch.oliumbi.platform.assets.api.ImageSummary(
                        image.getId().getImageId().toString(), image.getDescription()))
                .toList();
        return new ShowcaseDetail(
                showcase.getId().toString(),
                showcase.getSlug(),
                showcase.getTitle(),
                showcase.getBody() == null ? "" : showcase.getBody(),
                showcase.getLocation(),
                showcase.getGuestCount(),
                assets.find(publicImages, showcase.getImageId()),
                showcase.getPublishedOn() == null
                        ? null
                        : showcase.getPublishedOn().toString(),
                gallery);
    }

    static String excerpt(String markdown) {
        if (markdown == null) {
            return "";
        }
        var source = markdown.length() > EXCERPT_SOURCE_LIMIT ? markdown.substring(0, EXCERPT_SOURCE_LIMIT) : markdown;
        // Fenced code is outside the dialect, but legacy content may contain it.
        // Drop it before projecting the supported syntax to plain text.
        var text = markdownToPlainText(source.replaceAll("```[\\s\\S]*?(```|$)", " "))
                .replaceAll("\\s+", " ")
                .trim();
        if (text.length() <= EXCERPT_LENGTH) {
            return text;
        }
        var cut = text.substring(0, EXCERPT_LENGTH);
        var boundary = cut.lastIndexOf(' ');
        var shortened = boundary > EXCERPT_LENGTH / 2 ? cut.substring(0, boundary) : cut;
        return shortened.trim() + "\u2026";
    }

    private static String markdownToPlainText(String value) {
        var blocks = new ArrayList<String>();
        var paragraph = new ArrayList<String>();
        var listItems = new ArrayList<String>();
        var lines = value.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        for (var rawLine : lines) {
            var line = stripTrailing(rawLine);
            if (line.isBlank()) {
                flush(blocks, paragraph, " ");
                continue;
            }
            if (line.trim().equals("---")) {
                flush(blocks, paragraph, " ");
                flush(blocks, listItems, " ");
                continue;
            }
            var heading = heading(line);
            if (heading > 0) {
                flush(blocks, paragraph, " ");
                flush(blocks, listItems, " ");
                blocks.add(inlineText(line.substring(heading + 1)));
                continue;
            }
            if (line.startsWith("- ")) {
                flush(blocks, paragraph, " ");
                listItems.add(inlineText(line.substring(2)));
                continue;
            }
            if (line.startsWith("> ")) {
                flush(blocks, paragraph, " ");
                flush(blocks, listItems, " ");
                blocks.add(inlineText(line.substring(2)));
                continue;
            }
            flush(blocks, listItems, " ");
            paragraph.add(inlineText(line));
        }
        flush(blocks, paragraph, " ");
        flush(blocks, listItems, " ");
        return String.join("\n\n", blocks).replaceAll("[*_`]", "").trim();
    }

    private static void flush(List<String> blocks, List<String> lines, String separator) {
        if (lines.isEmpty()) {
            return;
        }
        blocks.add(String.join(separator, lines));
        lines.clear();
    }

    private static int heading(String line) {
        var level = 0;
        while (level < 3 && level < line.length() && line.charAt(level) == '#') {
            level += 1;
        }
        if (level == 0 || level >= line.length() || line.charAt(level) != ' ') {
            return 0;
        }
        return level;
    }

    private static String stripTrailing(String value) {
        var end = value.length();
        while (end > 0 && Character.isWhitespace(value.charAt(end - 1))) {
            end -= 1;
        }
        return value.substring(0, end);
    }

    private static String inlineText(String value) {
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

    private static TextToken inlineToken(String value, int start) {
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
        if (!StudioSupport.validLink(value.substring(labelEnd + 2, hrefEnd))) {
            return null;
        }
        return new TextToken(value.substring(start + 1, labelEnd), hrefEnd + 1);
    }

    private static TextToken wrappedTextToken(String value, int start, String marker) {
        var contentStart = start + 1;
        var end = value.indexOf(marker, contentStart);
        if (end <= contentStart) {
            return null;
        }
        return new TextToken(value.substring(contentStart, end), end + 1);
    }

    private record TextToken(String text, int end) {}
}
