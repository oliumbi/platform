package ch.oliumbi.platform.identity;

import jakarta.validation.Valid;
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

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/accounts")
public class AdminAccountController {

    private final AccountService accounts;
    private final IdentityAuthorization authorization;

    public AdminAccountController(AccountService accounts, IdentityAuthorization authorization) {
        this.accounts = accounts;
        this.authorization = authorization;
    }

    @GetMapping
    public PagedModel<AccountResponse> list(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @SortDefault(sort = {"createdAt", "id"}, direction = Sort.Direction.DESC) Pageable pageable) {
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
        this.authorization.requireAdmin(authorization);
        return accounts.create(request);
    }

    @PutMapping("/{accountId}")
    public AccountResponse update(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID accountId,
            @Valid @RequestBody AccountUpdateRequest request) {
        this.authorization.requireAdmin(authorization);
        return accounts.update(accountId, request);
    }

    @PutMapping("/{accountId}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID accountId,
            @Valid @RequestBody AccountPasswordRequest request) {
        this.authorization.requireAdmin(authorization);
        accounts.changePassword(accountId, request);
    }

    @DeleteMapping("/{accountId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID accountId) {
        this.authorization.requireAdmin(authorization);
        accounts.delete(accountId);
    }
}
