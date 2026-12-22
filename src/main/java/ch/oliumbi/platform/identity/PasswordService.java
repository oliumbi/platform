package ch.oliumbi.platform.identity;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

@Service
public class PasswordService {

    private static final int MAX_BCRYPT_BYTES = 72;
    private static final String DUMMY_INPUT = "identity-login-timing-equalizer";

    private final PasswordEncoder passwordEncoder;
    private final String dummyHash;

    public PasswordService(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
        this.dummyHash = passwordEncoder.encode(DUMMY_INPUT);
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
