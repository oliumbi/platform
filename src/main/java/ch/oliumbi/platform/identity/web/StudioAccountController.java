package ch.oliumbi.platform.identity.web;

import ch.oliumbi.platform.identity.api.AccountCreateRequest;
import ch.oliumbi.platform.identity.api.AccountDetailResponse;
import ch.oliumbi.platform.identity.api.AccountPasswordRequest;
import ch.oliumbi.platform.identity.api.AccountResponse;
import ch.oliumbi.platform.identity.api.AccountService;
import ch.oliumbi.platform.identity.api.AccountUpdateRequest;
import ch.oliumbi.platform.identity.api.AuditRecorder;
import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import ch.oliumbi.platform.shared.web.ApiException;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.data.web.SortDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/studio/accounts")
public class StudioAccountController {

    private static final String AUDIT_SITE = "studio";

    private final AccountService accounts;
    private final IdentityAuthorization authorization;
    private final AuditRecorder audits;

    public StudioAccountController(AccountService accounts, IdentityAuthorization authorization, AuditRecorder audits) {
        this.accounts = accounts;
        this.authorization = authorization;
        this.audits = audits;
    }

    @GetMapping
    public PagedModel<AccountResponse> list(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @SortDefault(
                            sort = {"createdAt", "id"},
                            direction = Sort.Direction.DESC)
                    Pageable pageable) {
        this.authorization.requireAdmin(authorization);
        return new PagedModel<>(accounts.list(pageable));
    }

    @GetMapping("/{accountId}")
    public AccountDetailResponse get(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID accountId) {
        this.authorization.requireAdmin(authorization);
        return accounts.get(accountId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse create(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid @RequestBody AccountCreateRequest request) {
        var actor = this.authorization.requireAdmin(authorization);
        var created = accounts.create(request);
        audits.record(
                actor, AUDIT_SITE, "account.create", "account", created.id().toString(), created.name());
        return created;
    }

    @PutMapping("/{accountId}")
    public AccountResponse update(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID accountId,
            @Valid @RequestBody AccountUpdateRequest request) {
        var actor = this.authorization.requireAdmin(authorization);
        if (actor.id().equals(accountId) && !Boolean.TRUE.equals(request.enabled())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "auth.forbidden", "Cannot disable your own account");
        }
        var updated = accounts.update(accountId, request);
        audits.record(
                actor,
                AUDIT_SITE,
                "account.update",
                "account",
                accountId.toString(),
                request.enabled() ? "enabled" : "disabled");
        return updated;
    }

    @PutMapping("/{accountId}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID accountId,
            @Valid @RequestBody AccountPasswordRequest request) {
        var actor = this.authorization.requireAdmin(authorization);
        accounts.changePassword(accountId, request);
        audits.record(actor, AUDIT_SITE, "account.password", "account", accountId.toString(), null);
    }

    @DeleteMapping("/{accountId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID accountId) {
        var actor = this.authorization.requireAdmin(authorization);
        if (actor.id().equals(accountId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "auth.forbidden", "Cannot delete your own account");
        }
        accounts.delete(accountId);
        audits.record(actor, AUDIT_SITE, "account.delete", "account", accountId.toString(), null);
    }
}
