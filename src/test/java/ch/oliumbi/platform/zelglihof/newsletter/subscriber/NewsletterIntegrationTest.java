package ch.oliumbi.platform.zelglihof.newsletter.subscriber;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(
        properties = {
            "ZELGLIHOF_REQUESTS_EMAIL=inbox@zelglihof.test",
            "ZELGLIHOF_NEWSLETTER_EMAIL=newsletter@zelglihof.test",
            "MESSAGING_SENDER_EMAIL=sender@zelglihof.test",
            "ZELGLIHOF_PUBLIC_URL=https://zelglihof.test",
            "messaging.worker.initial-delay-ms=3600000"
        })
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class NewsletterIntegrationTest {

    private static final Pattern CONFIRM_TOKEN = Pattern.compile("/newsletter/confirm/([A-Za-z0-9_-]{43})");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("PLATFORM_TEST_JDBC_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("PLATFORM_TEST_DATABASE_USER"));
        registry.add("spring.datasource.password", () -> System.getenv("PLATFORM_TEST_DATABASE_PASSWORD"));
    }

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @BeforeEach
    void clean() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        jdbc.update("DELETE FROM queue.message");
        jdbc.update("DELETE FROM studio.notification");
        jdbc.update("DELETE FROM studio.account_notification");
        jdbc.update("DELETE FROM identity.account");
        jdbc.update("DELETE FROM zelglihof.subscriber");
    }

    @Test
    void signupConfirmResendDelayAndWelcomeEmail() throws Exception {
        mvc.perform(post("/api/v1/public/zelglihof/newsletter/subscriptions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":" Person@Example.COM ","website":""}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("confirmation-sent"));

        var subscriber = subscriber("person@example.com");
        var unsubscribeToken = (String) subscriber.get("unsubscribe_token");
        var firstHash = (String) subscriber.get("confirmation_token_hash");
        assertThat(subscriber.get("status")).isEqualTo("pending");
        assertThat(unsubscribeToken).matches("[A-Za-z0-9_-]{43}");
        assertThat(firstHash).matches("[0-9a-f]{64}");

        var firstToken = confirmTokens("person@example.com").getFirst();
        assertThat(firstHash).isEqualTo(sha256(firstToken));

        var confirmation = latestMessage("person@example.com", "Newsletter best\u00e4tigen");
        assertThat(confirmation.get("sender")).isEqualTo("newsletter@zelglihof.test");
        assertThat(confirmation.get("reply_to")).isEqualTo("inbox@zelglihof.test");
        assertThat(confirmation.get("mailbox")).isEqualTo("zelglihof-newsletter");
        assertThat(confirmation.get("list_unsubscribe")).isNull();
        assertThat(confirmation.get("correlation_id")).isNull();
        assertThat((String) confirmation.get("text"))
                .contains("innerhalb von 48 Stunden", "https://zelglihof.test/newsletter/confirm/" + firstToken);
        assertThat((String) confirmation.get("html"))
                .contains("https://zelglihof.test/newsletter/confirm/" + firstToken);

        mvc.perform(post("/api/v1/public/zelglihof/newsletter/subscriptions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"person@example.com","website":""}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("suppressed"));
        assertThat(
                        count(
                                "SELECT count(*) FROM queue.message WHERE recipient = 'person@example.com' AND subject = 'Newsletter best\u00e4tigen'"))
                .isEqualTo(1);

        jdbc.update(
                "UPDATE zelglihof.subscriber SET requested_at = now() - interval '6 minutes' WHERE email = 'person@example.com'");
        mvc.perform(post("/api/v1/public/zelglihof/newsletter/subscriptions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"person@example.com","website":""}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("confirmation-sent"));
        var tokens = confirmTokens("person@example.com");
        assertThat(tokens).hasSize(2);
        var secondToken = tokens.stream()
                .filter(token -> !token.equals(firstToken))
                .findFirst()
                .orElseThrow();
        var resent = subscriber("person@example.com");
        assertThat(resent.get("confirmation_token_hash")).isEqualTo(sha256(secondToken));
        assertThat(resent.get("confirmation_token_hash")).isNotEqualTo(firstHash);
        assertThat(resent.get("unsubscribe_token")).isEqualTo(unsubscribeToken);

        mvc.perform(post("/api/v1/public/zelglihof/newsletter/confirmations/{token}", secondToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("confirmed"));
        var active = subscriber("person@example.com");
        assertThat(active.get("status")).isEqualTo("active");
        assertThat(active.get("confirmed_at")).isNotNull();

        var welcome = latestMessage("person@example.com", "Willkommen beim Zelglihof");
        var unsubscribeUrl = "https://zelglihof.test/newsletter/unsubscribe/" + unsubscribeToken;
        assertThat(welcome.get("sender")).isEqualTo("newsletter@zelglihof.test");
        assertThat(welcome.get("reply_to")).isEqualTo("inbox@zelglihof.test");
        assertThat(welcome.get("mailbox")).isEqualTo("zelglihof-newsletter");
        assertThat(welcome.get("list_unsubscribe")).isEqualTo(unsubscribeUrl);
        assertThat((String) welcome.get("text")).contains("Abmelden: " + unsubscribeUrl);
        assertThat((String) welcome.get("html")).contains(unsubscribeUrl);

        mvc.perform(post("/api/v1/public/zelglihof/newsletter/confirmations/{token}", secondToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("already-confirmed"));
        assertThat(
                        count(
                                "SELECT count(*) FROM queue.message WHERE recipient = 'person@example.com' AND subject = 'Willkommen beim Zelglihof'"))
                .isEqualTo(1);

        mvc.perform(post("/api/v1/public/zelglihof/newsletter/subscriptions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"person@example.com","website":""}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("suppressed"));
        assertThat(subscriber("person@example.com").get("status")).isEqualTo("active");
        assertThat(count("SELECT count(*) FROM queue.message WHERE recipient = 'person@example.com'"))
                .isEqualTo(3);

        mvc.perform(post("/api/v1/public/zelglihof/newsletter/confirmations/{token}", "not-a-real-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("invalid"));
    }

    @Test
    void confirmationExpiresAfter48HoursAndUnsubscribedCannotConfirm() throws Exception {
        mvc.perform(post("/api/v1/public/zelglihof/newsletter/subscriptions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"expired@example.test"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("confirmation-sent"));
        var expiredToken = confirmTokens("expired@example.test").getFirst();
        jdbc.update(
                "UPDATE zelglihof.subscriber SET requested_at = now() - interval '49 hours' WHERE email = 'expired@example.test'");

        mvc.perform(post("/api/v1/public/zelglihof/newsletter/confirmations/{token}", expiredToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("expired"));
        assertThat(subscriber("expired@example.test").get("status")).isEqualTo("pending");
        assertThat(
                        count(
                                "SELECT count(*) FROM queue.message WHERE recipient = 'expired@example.test' AND subject = 'Willkommen beim Zelglihof'"))
                .isZero();

        mvc.perform(post("/api/v1/public/zelglihof/newsletter/confirmations/{token}", "missing"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("invalid"));

        mvc.perform(post("/api/v1/public/zelglihof/newsletter/subscriptions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"gone@example.test"}
                                """))
                .andExpect(status().isOk());
        var confirmToken = confirmTokens("gone@example.test").getFirst();
        var unsubscribeToken = (String) subscriber("gone@example.test").get("unsubscribe_token");
        mvc.perform(post("/api/v1/public/zelglihof/newsletter/unsubscribes/{token}", unsubscribeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("unsubscribed"));
        mvc.perform(post("/api/v1/public/zelglihof/newsletter/confirmations/{token}", confirmToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("invalid"));
        assertThat(subscriber("gone@example.test").get("status")).isEqualTo("unsubscribed");
    }

    @Test
    void unsubscribeIsIdempotentAndResubscribeKeepsUnsubscribeToken() throws Exception {
        mvc.perform(post("/api/v1/public/zelglihof/newsletter/subscriptions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"reader@example.test","website":""}
                                """))
                .andExpect(status().isOk());
        var firstToken = confirmTokens("reader@example.test").getFirst();
        var originalUnsubscribe = (String) subscriber("reader@example.test").get("unsubscribe_token");

        mvc.perform(post("/api/v1/public/zelglihof/newsletter/unsubscribes/{token}", originalUnsubscribe))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("unsubscribed"));
        var unsubscribed = subscriber("reader@example.test");
        assertThat(unsubscribed.get("status")).isEqualTo("unsubscribed");
        assertThat(unsubscribed.get("unsubscribed_at")).isNotNull();

        mvc.perform(post("/api/v1/public/zelglihof/newsletter/unsubscribes/{token}", originalUnsubscribe))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("already-unsubscribed"));
        mvc.perform(post("/api/v1/public/zelglihof/newsletter/unsubscribes/{token}", "invalid-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("invalid"));

        mvc.perform(post("/api/v1/public/zelglihof/newsletter/subscriptions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"reader@example.test"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("confirmation-sent"));
        var tokens = confirmTokens("reader@example.test");
        assertThat(tokens).hasSize(2);
        var reToken = tokens.stream()
                .filter(token -> !token.equals(firstToken))
                .findFirst()
                .orElseThrow();
        var pendingAgain = subscriber("reader@example.test");
        assertThat(pendingAgain.get("status")).isEqualTo("pending");
        assertThat(pendingAgain.get("unsubscribe_token")).isEqualTo(originalUnsubscribe);

        mvc.perform(post("/api/v1/public/zelglihof/newsletter/confirmations/{token}", reToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("confirmed"));
        var welcome = latestMessage("reader@example.test", "Willkommen beim Zelglihof");
        assertThat(welcome.get("list_unsubscribe"))
                .isEqualTo("https://zelglihof.test/newsletter/unsubscribe/" + originalUnsubscribe);
        assertThat((String) welcome.get("text")).contains(originalUnsubscribe);

        mvc.perform(post("/api/v1/public/zelglihof/newsletter/unsubscribes/{token}", originalUnsubscribe))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("unsubscribed"));
        assertThat(subscriber("reader@example.test").get("status")).isEqualTo("unsubscribed");
    }

    @Test
    void honeypotAndValidationDoNotWrite() throws Exception {
        mvc.perform(post("/api/v1/public/zelglihof/newsletter/subscriptions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"bot@example.test","website":"https://spam.test"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("confirmation-sent"));
        assertThat(count("SELECT count(*) FROM zelglihof.subscriber WHERE email = 'bot@example.test'"))
                .isZero();
        assertThat(count("SELECT count(*) FROM queue.message")).isZero();

        mvc.perform(post("/api/v1/public/zelglihof/newsletter/subscriptions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"not-an-email"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        mvc.perform(post("/api/v1/public/zelglihof/newsletter/subscriptions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"no-website@example.test"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("confirmation-sent"));
        assertThat(count("SELECT count(*) FROM zelglihof.subscriber WHERE email = 'no-website@example.test'"))
                .isEqualTo(1);

        for (var email : new String[] {"a@b", "   ", "a@b.c"}) {
            mvc.perform(post("/api/v1/public/zelglihof/newsletter/subscriptions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email":"%s"}
                                    """.formatted(email)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("validation.failed"));
        }
        mvc.perform(post("/api/v1/public/zelglihof/newsletter/subscriptions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"spam@example.test","website":"   "}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("confirmation-sent"));
        assertThat(count("SELECT count(*) FROM zelglihof.subscriber WHERE email = 'spam@example.test'"))
                .isZero();
        mvc.perform(post("/api/v1/public/zelglihof/newsletter/subscriptions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"extra@example.test","website":"","extra":true}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
    }

    private Map<String, Object> subscriber(String email) {
        return jdbc.queryForMap("SELECT * FROM zelglihof.subscriber WHERE email = ?", email);
    }

    private List<String> confirmTokens(String email) {
        return jdbc.queryForList("""
                SELECT text FROM queue.message
                WHERE recipient = ? AND subject = 'Newsletter best\u00e4tigen'
                ORDER BY created_at ASC, id ASC
                """, String.class, email).stream()
                .map(this::extractToken)
                .toList();
    }

    private String extractToken(String text) {
        var matcher = CONFIRM_TOKEN.matcher(text);
        if (!matcher.find()) {
            throw new IllegalStateException("No confirmation token in: " + text);
        }
        return matcher.group(1);
    }

    private Map<String, Object> latestMessage(String recipient, String subject) {
        return jdbc.queryForMap("""
                SELECT recipient, sender, reply_to, subject, text, html, mailbox, list_unsubscribe, correlation_id
                FROM queue.message
                WHERE recipient = ? AND subject = ?
                ORDER BY created_at DESC, id DESC
                LIMIT 1
                """, recipient, subject);
    }

    private int count(String sql) {
        var value = jdbc.queryForObject(sql, Integer.class);
        return value == null ? 0 : value;
    }

    private static String sha256(String value) {
        try {
            var digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}
