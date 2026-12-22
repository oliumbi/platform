package ch.oliumbi.platform.identity.security;

import ch.oliumbi.platform.shared.web.ApiException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class PasswordService {

    public static final String REQUIREMENTS_MESSAGE = "Password must have at least 10 characters, an uppercase letter, "
            + "a lowercase letter and a number, and must not exceed 72 UTF-8 bytes";

    private static final int MIN_PASSWORD_CHARACTERS = 10;
    private static final int MAX_BCRYPT_BYTES = 72;
    private static final String DUMMY_INPUT = "identity-login-timing-equalizer";

    private final PasswordEncoder passwordEncoder;
    private final String dummyHash;

    public PasswordService(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
        this.dummyHash = passwordEncoder.encode(DUMMY_INPUT);
    }

    public String encode(String password) {
        if (!isValidPolicy(password)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", REQUIREMENTS_MESSAGE);
        }
        return passwordEncoder.encode(password);
    }

    public boolean meetsRequirements(String password) {
        return isValidPolicy(password);
    }

    public static boolean isValidPolicy(String password) {
        return isSupportedByBcrypt(password)
                && password.codePointCount(0, password.length()) >= MIN_PASSWORD_CHARACTERS
                && password.codePoints().anyMatch(Character::isUpperCase)
                && password.codePoints().anyMatch(Character::isLowerCase)
                && password.codePoints().anyMatch(Character::isDigit);
    }

    public boolean matches(String password, String passwordHash) {
        return isSupportedByBcrypt(password) && passwordEncoder.matches(password, passwordHash);
    }

    public boolean matchesDummy(String password) {
        return matches(password, dummyHash);
    }

    private static boolean isSupportedByBcrypt(String password) {
        return password != null
                && !password.isBlank()
                && password.getBytes(StandardCharsets.UTF_8).length <= MAX_BCRYPT_BYTES;
    }
}
