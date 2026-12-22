package ch.oliumbi.platform.identity.web;

import ch.oliumbi.platform.identity.api.AccountPasswordRequest;
import ch.oliumbi.platform.identity.api.AccountProfileUpdateRequest;
import ch.oliumbi.platform.identity.api.AccountResponse;
import ch.oliumbi.platform.identity.api.AccountService;
import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/account")
public class ProfileController {

    private final AccountService accounts;
    private final IdentityAuthorization authorization;

    public ProfileController(AccountService accounts, IdentityAuthorization authorization) {
        this.accounts = accounts;
        this.authorization = authorization;
    }

    @GetMapping("/profile")
    public AccountResponse profile(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        var actor = this.authorization.requireActor(authorization);
        return accounts.profile(actor.id());
    }

    @PutMapping("/profile")
    public AccountResponse updateProfile(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid @RequestBody AccountProfileUpdateRequest request) {
        var actor = this.authorization.requireActor(authorization);
        return accounts.updateProfile(actor.id(), request);
    }

    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid @RequestBody AccountPasswordRequest request) {
        var actor = this.authorization.requireActor(authorization);
        accounts.changePassword(actor.id(), request);
    }
}
