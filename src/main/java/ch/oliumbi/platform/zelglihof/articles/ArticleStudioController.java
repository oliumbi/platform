package ch.oliumbi.platform.zelglihof.articles;

import ch.oliumbi.platform.identity.api.AuditRecorder;
import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import ch.oliumbi.platform.zelglihof.articles.ArticleStudioModels.ArticleInput;
import ch.oliumbi.platform.zelglihof.articles.ArticleStudioModels.ArticleResponse;
import ch.oliumbi.platform.zelglihof.articles.ArticleStudioModels.ArticleUpdate;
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

@RestController("zelglihofArticleStudioController")
@RequestMapping("/api/v1/studio/zelglihof/articles")
public class ArticleStudioController {

    private static final String SITE = "zelglihof";

    private final ArticleStudioService articles;
    private final IdentityAuthorization authorization;
    private final AuditRecorder audits;

    public ArticleStudioController(ArticleStudioService articles,
                                   IdentityAuthorization authorization,
                                   AuditRecorder audits) {
        this.articles = articles;
        this.authorization = authorization;
        this.audits = audits;
    }

    @GetMapping
    public PagedModel<ArticleResponse> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort) {
        this.authorization.requireManager(authorization, SITE);
        return articles.list(page, size, search, sort);
    }

    @GetMapping("/{id}")
    public ArticleResponse get(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        this.authorization.requireManager(authorization, SITE);
        return articles.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ArticleResponse create(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody ArticleInput request) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var created = articles.create(request);
        audits.record(actor, SITE, "article.create", "article", created.id(), null);
        return created;
    }

    @PutMapping("/{id}")
    public ArticleResponse update(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id,
            @Valid @RequestBody ArticleUpdate request) {
        var actor = this.authorization.requireManager(authorization, SITE);
        var updated = articles.update(id, request.values(), request.updatedAt());
        audits.record(actor, SITE, "article.update", "article", id.toString(), null);
        return updated;
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID id) {
        var actor = this.authorization.requireManager(authorization, SITE);
        articles.delete(id);
        audits.record(actor, SITE, "article.delete", "article", id.toString(), null);
    }
}
