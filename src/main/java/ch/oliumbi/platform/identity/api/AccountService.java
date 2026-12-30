package ch.oliumbi.platform.identity.api;

import ch.oliumbi.platform.identity.data.AccountEntity;
import ch.oliumbi.platform.identity.data.AccountPermissionRepository;
import ch.oliumbi.platform.identity.data.AccountRepository;
import ch.oliumbi.platform.identity.data.AccountSessionRepository;
import ch.oliumbi.platform.identity.domain.IdentityInputNormalizer;
import ch.oliumbi.platform.identity.security.PasswordService;
import ch.oliumbi.platform.shared.web.ApiException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private final AccountRepository accounts;
    private final AccountPermissionRepository permissions;
    private final AccountSessionRepository sessions;
    private final IdentityInputNormalizer normalizer;
    private final PasswordService passwords;

    public AccountService(
            AccountRepository accounts,
            AccountPermissionRepository permissions,
            AccountSessionRepository sessions,
            IdentityInputNormalizer normalizer,
            PasswordService passwords) {
        this.accounts = accounts;
        this.permissions = permissions;
        this.sessions = sessions;
        this.normalizer = normalizer;
        this.passwords = passwords;
    }

    @Transactional(readOnly = true)
    public Page<AccountResponse> list(Pageable pageable) {
        return accounts.findAll(pageable).map(AccountResponse::fromAccount);
    }

    @Transactional(readOnly = true)
    public AccountDetailResponse get(UUID id) {
        var account = accounts.findById(id).orElseThrow(AccountService::notFound);
        return AccountDetailResponse.fromAccount(account, permissions.findPermissionNames(id));
    }

    @Transactional(readOnly = true)
    public AccountResponse profile(UUID id) {
        return AccountResponse.fromAccount(accounts.findById(id).orElseThrow(AccountService::notFound));
    }

    @Transactional(readOnly = true)
    public void requireExists(UUID id) {
        if (!accounts.existsById(id)) {
            throw notFound();
        }
    }

    @Transactional(readOnly = true)
    public List<String> permissionNames(UUID id) {
        return permissions.findPermissionNames(id);
    }

    @Transactional
    public AccountResponse create(AccountCreateRequest request) {
        var name = normalizer.normalizeName(request.name());
        var email = normalizer.normalizeEmail(request.email());

        if (accounts.existsByNameOrEmail(name, email)) {
            throw conflict();
        }

        var account = new AccountEntity(name, email, passwords.encode(request.password()), true);
        try {
            return AccountResponse.fromAccount(accounts.saveAndFlush(account));
        } catch (DataIntegrityViolationException alreadyExists) {
            throw conflict();
        }
    }

    @Transactional
    public AccountResponse update(UUID id, AccountUpdateRequest request) {
        var account = accounts.findLockedById(id).orElseThrow(AccountService::notFound);

        updateDetails(id, account, request.name(), request.email());
        account.setEnabled(request.enabled());
        if (!request.enabled()) {
            sessions.revokeByAccountId(id, Instant.now());
        }

        return save(account);
    }

    @Transactional
    public AccountResponse updateProfile(UUID id, AccountProfileUpdateRequest request) {
        var account = accounts.findLockedById(id).orElseThrow(AccountService::notFound);

        updateDetails(id, account, request.name(), request.email());
        return save(account);
    }

    @Transactional
    public void changePassword(UUID id, AccountPasswordRequest request) {
        var account = accounts.findLockedById(id).orElseThrow(AccountService::notFound);

        account.setPasswordHash(passwords.encode(request.password()));
        accounts.save(account);
        sessions.revokeByAccountId(id, Instant.now());
    }

    @Transactional
    public void delete(UUID id) {
        var account = accounts.findLockedById(id).orElseThrow(AccountService::notFound);
        accounts.delete(account);
        accounts.flush();
    }

    private AccountResponse save(AccountEntity account) {
        try {
            return AccountResponse.fromAccount(accounts.saveAndFlush(account));
        } catch (DataIntegrityViolationException alreadyExists) {
            throw conflict();
        }
    }

    private void updateDetails(UUID id, AccountEntity account, String requestedName, String requestedEmail) {
        var name = normalizer.normalizeName(requestedName);
        var email = normalizer.normalizeEmail(requestedEmail);

        if (!isAvailable(name, email, id)) {
            throw conflict();
        }

        account.setName(name);
        account.setEmail(email);
    }

    private boolean isAvailable(String name, String email, UUID excludedAccountId) {
        return accounts.findByNameOrEmail(name, email).stream()
                .allMatch(account -> account.getId().equals(excludedAccountId));
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "identity.not_found", "Account not found");
    }

    private static ApiException conflict() {
        return new ApiException(HttpStatus.CONFLICT, "identity.conflict", "Name or email already in use");
    }
}
