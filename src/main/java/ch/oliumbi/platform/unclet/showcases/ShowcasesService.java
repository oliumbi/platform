package ch.oliumbi.platform.unclet.showcases;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.shared.web.ApiException;
import java.time.LocalDate;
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

    private final ShowcaseRepository showcases;
    private final ShowcaseImageRepository images;
    private final AssetsService assets;

    public ShowcasesService(ShowcaseRepository showcases, ShowcaseImageRepository images, AssetsService assets) {
        this.showcases = showcases;
        this.images = images;
        this.assets = assets;
    }

    @Transactional(readOnly = true)
    public ShowcasesResponse page(int page) {
        var result = showcases.findByPublishedTrueAndPublishedOnLessThanEqual(
                LocalDate.now(),
                PageRequest.of(
                        page,
                        PAGE_SIZE,
                        Sort.by(Sort.Order.desc("publishedOn"), Sort.Order.desc("createdAt"), Sort.Order.asc("id"))));
        var imageMap = assets.publicImages(result.getContent().stream()
                .map(ShowcaseEntity::getImageId)
                .filter(Objects::nonNull)
                .toList());
        return new ShowcasesResponse(
                result.getContent().stream()
                        .map(showcase -> new ShowcaseSummary(
                                showcase.getId().toString(),
                                showcase.getSlug(),
                                showcase.getTitle(),
                                excerpt(showcase.getBody()),
                                showcase.getLocation(),
                                showcase.getGuestCount(),
                                assets.find(imageMap, showcase.getImageId())))
                        .toList(),
                result.hasNext() ? result.getNumber() + 1 : null);
    }

    @Transactional(readOnly = true)
    public ShowcaseDetail detail(String slug) {
        var showcase = showcases
                .findBySlugAndPublishedTrueAndPublishedOnLessThanEqual(slug, LocalDate.now())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "resource.not_found", "Showcase not found"));
        var imageMap = assets.publicImages(java.util.Collections.singletonList(showcase.getImageId()));
        var gallery = images.findByIdShowcaseIdOrderByCreatedAtAscIdImageIdAsc(showcase.getId()).stream()
                .filter(image -> !image.getId().getImageId().equals(showcase.getImageId()))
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
                assets.find(imageMap, showcase.getImageId()),
                showcase.getPublishedOn() == null
                        ? null
                        : showcase.getPublishedOn().toString(),
                gallery);
    }

    static String excerpt(String markdown) {
        if (markdown == null) {
            return "";
        }
        var text = markdown.replaceAll("(?s)```.*?(```|$)", " ")
                .replaceAll("!\\[[^\\]]*]\\([^)]*\\)", " ")
                .replaceAll("\\[([^\\]]+)]\\([^)]*\\)", "$1")
                .replaceAll("[#>*_`~-]", " ")
                .replaceAll("\\s+", " ")
                .trim();
        if (text.length() <= EXCERPT_LENGTH) {
            return text;
        }
        var cut = text.substring(0, EXCERPT_LENGTH);
        var boundary = cut.lastIndexOf(' ');
        return (boundary > EXCERPT_LENGTH / 2 ? cut.substring(0, boundary) : cut).trim() + "…";
    }
}
