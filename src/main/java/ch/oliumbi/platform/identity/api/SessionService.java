package ch.oliumbi.platform.identity.api;

import ch.oliumbi.platform.identity.data.AccountEntity;
import ch.oliumbi.platform.identity.data.AccountPermissionRepository;
import ch.oliumbi.platform.identity.data.AccountRepository;
import ch.oliumbi.platform.identity.data.AccountSessionEntity;
import ch.oliumbi.platform.identity.data.AccountSessionRepository;
import ch.oliumbi.platform.identity.security.PasswordService;
import ch.oliumbi.platform.identity.security.TokenService;
import ch.oliumbi.platform.shared.web.ApiException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SessionService {

    private static final int SESSION_EXPIRATION_DAYS = 7;
    private static final int LAST_SEEN_WRITE_INTERVAL_MINUTES = 5;
    private static final int MAX_TOKEN_LENGTH = 64;

    private final AccountRepository accounts;
    private final AccountPermissionRepository permissions;
    private final AccountSessionRepository sessions;
    private final TokenService tokens;
    private final PasswordService passwords;

    public SessionService(
            AccountRepository accounts,
            AccountPermissionRepository permissions,
            AccountSessionRepository sessions,
            TokenService tokens,
            PasswordService passwords) {
        this.accounts = accounts;
        this.permissions = permissions;
        this.sessions = sessions;
        this.tokens = tokens;
        this.passwords = passwords;
    }

    @Transactional
    public SessionCreateResponse create(SessionCreateRequest request) {
        if ((request.name() != null && request.name().length() > 255)
                || (request.password() != null && request.password().length() > 72)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", "Invalid login request");
        }
        var name = request.name() == null ? "" : request.name().trim().toLowerCase(Locale.ROOT);
        // The account row lock serializes login with password change/disable
        // (which lock the same row and revoke sessions in the same transaction).
        var account = accounts.findByNameAndEnabledTrue(name);
        if (account.isEmpty()) {
            passwords.matchesDummy(request.password());
            throw unauthorized();
        }
        if (!passwords.matches(request.password(), account.get().getPasswordHash())) {
            throw unauthorized();
        }

        var token = tokens.generate();
        var now = Instant.now();
        var expiresAt = now.plus(SESSION_EXPIRATION_DAYS, ChronoUnit.DAYS);
        sessions.save(new AccountSessionEntity(account.get(), tokens.hash(token), expiresAt, now));
        return new SessionCreateResponse(token, expiresAt, actor(account.get()));
    }

    @Transactional
    public ActorResponse validate(String token) {
        if (token == null || token.isBlank() || token.length() > MAX_TOKEN_LENGTH) {
            throw unauthorized();
        }
        var now = Instant.now();
        var session = sessions.findValidSession(tokens.hash(token), now).orElseThrow(SessionService::unauthorized);
        if (session.getLastSeenAt().isBefore(now.minus(LAST_SEEN_WRITE_INTERVAL_MINUTES, ChronoUnit.MINUTES))) {
            session.setLastSeenAt(now);
        }
        return actor(session.getAccount());
    }

    @Transactional
    public void revoke(String token) {
        if (token == null || token.isBlank() || token.length() > MAX_TOKEN_LENGTH) {
            return;
        }
        sessions.revokeByTokenHash(tokens.hash(token), Instant.now());
    }

    private ActorResponse actor(AccountEntity account) {
        return new ActorResponse(account.getId(), account.getName(), permissions.findPermissionNames(account.getId()));
    }

    private static ApiException unauthorized() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "auth.unauthorized", "Invalid or expired session");
    }
}
