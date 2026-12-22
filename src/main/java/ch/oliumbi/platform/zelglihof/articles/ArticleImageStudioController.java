package ch.oliumbi.platform.zelglihof.articles;

import ch.oliumbi.platform.identity.api.AuditRecorder;
import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import ch.oliumbi.platform.zelglihof.articles.ArticleImageStudioModels.ArticleImageInput;
import ch.oliumbi.platform.zelglihof.articles.ArticleImageStudioModels.ArticleImageResponse;
import ch.oliumbi.platform.zelglihof.articles.ArticleImageStudioModels.ArticleImageUpdate;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController("zelglihofArticleImageStudioController")
@RequestMapping("/api/v1/studio/zelglihof/article-images")
public class ArticleImageStudioController {

    private static final String SITE = "zelglihof";

    private final ArticleImageStudioService articleImages;
    private final IdentityAuthorization authorization;
    private final AuditRecorder audits;

    public ArticleImageStudioController(ArticleImageStudioService articleImages,
                                        IdentityAuthorization authorization,
                                        AuditRecorder audits) {
        this.articleImages = articleImages;
        this.authorization = authorization;
        this.audits = audits;
    }

    @GetMapping
    public PagedModel<ArticleImageResponse> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String articleId,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        this.authorization.requireManager(authorization, SITE);
        return articleImages.list(articleId, page, size, search, sort);
    }

    @GetMapping("/{articleId}/{imageId}")
    public ArticleImageResponse get(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID articleId,
            @PathVariable UUID imageId) {
        this.authorization.requireManager(authorization, SITE);
        return articleImages.get(articleId, imageId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ArticleImageResponse create(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody ArticleImageInput request) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var created = articleImages.create(request);
        audits.record(actor, SITE, "article-image.create", "article-image",
                composite(created.articleId(), created.imageId()), null);
        return created;
    }

    @PutMapping("/{articleId}/{imageId}")
    public ArticleImageResponse update(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID articleId,
            @PathVariable UUID imageId,
            @Valid @RequestBody ArticleImageUpdate request) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var updated = articleImages.update(articleId, imageId, request.values(), request.updatedAt());
        audits.record(actor, SITE, "article-image.update", "article-image",
                composite(articleId, imageId), null);
        return updated;
    }

    @DeleteMapping("/{articleId}/{imageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID articleId,
            @PathVariable UUID imageId) {
        var actor = this.authorization.requireManager(authorization, SITE);
        articleImages.delete(articleId, imageId);
        audits.record(actor, SITE, "article-image.delete", "article-image",
                composite(articleId, imageId), null);
    }

    private static String composite(Object first, Object second) {
        return first + "/" + second;
    }
}
