package ch.oliumbi.platform.messaging.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.oliumbi.platform.identity.api.SessionCreateRequest;
import ch.oliumbi.platform.identity.api.SessionService;
import ch.oliumbi.platform.messaging.api.EmailMessage;
import ch.oliumbi.platform.messaging.api.QueueService;
import ch.oliumbi.platform.messaging.delivery.MailboxSenders;
import ch.oliumbi.platform.messaging.processing.MessageWorker;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(properties = {"messaging.worker.initial-delay-ms=3600000"})
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class MessagingIntegrationTest {

    private static final String PASSWORD = "Password123";

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("PLATFORM_TEST_JDBC_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("PLATFORM_TEST_DATABASE_USER"));
        registry.add("spring.datasource.password", () -> System.getenv("PLATFORM_TEST_DATABASE_PASSWORD"));
    }

    @MockitoBean
    private MailboxSenders mailboxSenders;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private QueueService queue;

    @Autowired
    private MessageWorker worker;

    @Autowired
    private SessionService sessions;

    @Autowired
    private PasswordEncoder passwords;

    private final JavaMailSender mailSender = mock(JavaMailSender.class);

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        jdbc.update("DELETE FROM messaging.message_attempt");
        jdbc.update("DELETE FROM messaging.message");
        jdbc.update("DELETE FROM queue.message");
        jdbc.update("DELETE FROM identity.account");

        when(mailboxSenders.find("default"))
                .thenReturn(Optional.of(new MailboxSenders.Sender(mailSender, "sender@zelglihof.test")));
        when(mailSender.createMimeMessage()).thenAnswer(invocation -> new MimeMessage((Session) null));
    }

    @Test
    void consumesQueueRowDeliversEmailAndRecordsAttempt() throws Exception {
        var correlationId = UUID.randomUUID();
        var queueId = queue.enqueue(new EmailMessage(
                "zelglihof",
                "sender@zelglihof.test",
                "visitor@example.test",
                "reply@example.test",
                "Neue Reservation",
                "Plain body",
                "<p>Plain body</p>",
                "default",
                correlationId,
                "https://zelglihof.test/unsubscribe"));

        worker.accept();

        assertThat(count("SELECT count(*) FROM queue.message")).isZero();
        var pending = jdbc.queryForMap("""
                SELECT message.id, message.status, message.attempt_count, message.mailbox, message.correlation_id,
                       message.requested_at, message.available_at
                FROM messaging.message message WHERE message.queue_id = ?
                """, queueId);
        assertThat(pending.get("status")).isEqualTo("PENDING");
        assertThat(pending.get("attempt_count")).isEqualTo(0);
        assertThat(pending.get("mailbox")).isEqualTo("default");
        assertThat(pending.get("correlation_id")).isEqualTo(correlationId);
        assertThat(pending.get("requested_at")).isNotNull();
        assertThat(pending.get("available_at")).isNotNull();

        worker.deliver();

        var captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        var sent = captor.getValue();
        assertThat(sent.getSubject()).isEqualTo("Neue Reservation");
        assertThat(sent.getHeader("List-Unsubscribe", null)).isEqualTo("<https://zelglihof.test/unsubscribe>");
        assertThat(sent.getHeader("List-Unsubscribe-Post", null)).isEqualTo("List-Unsubscribe=One-Click");

        var message = jdbc.queryForMap("""
                SELECT id, status, attempt_count, available_at, locked_at, finished_at
                FROM messaging.message WHERE queue_id = ?
                """, queueId);
        assertThat(message.get("status")).isEqualTo("SENT");
        assertThat(message.get("attempt_count")).isEqualTo(1);
        assertThat(message.get("available_at")).isNull();
        assertThat(message.get("locked_at")).isNull();
        assertThat(message.get("finished_at")).isNotNull();

        var attempt = jdbc.queryForMap("""
                SELECT attempt_number, outcome, detail, started_at, finished_at
                FROM messaging.message_attempt WHERE message_id = ?
                """, message.get("id"));
        assertThat(attempt.get("attempt_number")).isEqualTo(1);
        assertThat(attempt.get("outcome")).isEqualTo("SENT");
        assertThat(attempt.get("detail")).isNull();
        assertThat(attempt.get("started_at")).isNotNull();
        assertThat(attempt.get("finished_at")).isNotNull();
    }

    @Test
    void retriesFailedDeliveryWithBackoffAndKeepsAttemptHistory() {
        doThrow(new MailSendException(
                        "Mail server connection failed",
                        new MessagingException("refused"),
                        Map.of(new MimeMessage((Session) null), new MessagingException("refused"))))
                .doNothing()
                .when(mailSender)
                .send(any(MimeMessage.class));
        var queueId = queue.enqueue(validMessage("visitor@example.test", UUID.randomUUID()));

        worker.accept();
        worker.deliver();

        var retry = jdbc.queryForMap("""
                SELECT status, attempt_count, available_at, finished_at
                FROM messaging.message WHERE queue_id = ?
                """, queueId);
        assertThat(retry.get("status")).isEqualTo("PENDING");
        assertThat(retry.get("attempt_count")).isEqualTo(1);
        assertThat(retry.get("available_at")).isNotNull();
        assertThat(retry.get("finished_at")).isNull();
        var retryAttempt = jdbc.queryForMap("""
                SELECT outcome, detail->>'code' AS code, finished_at
                FROM messaging.message_attempt ORDER BY attempt_number LIMIT 1
                """);
        assertThat(retryAttempt.get("outcome")).isEqualTo("RETRY");
        assertThat(retryAttempt.get("code")).isEqualTo("SMTP_DELIVERY_FAILED");
        assertThat(retryAttempt.get("finished_at")).isNotNull();

        jdbc.update(
                "UPDATE messaging.message SET available_at = now() - interval '1 second' WHERE queue_id = ?", queueId);
        worker.deliver();

        verify(mailSender, times(2)).send(any(MimeMessage.class));
        var sent = jdbc.queryForMap(
                "SELECT status, attempt_count, finished_at FROM messaging.message WHERE queue_id = ?", queueId);
        assertThat(sent.get("status")).isEqualTo("SENT");
        assertThat(sent.get("attempt_count")).isEqualTo(2);
        assertThat(sent.get("finished_at")).isNotNull();
        var outcomes = jdbc.queryForList("""
                SELECT outcome FROM messaging.message_attempt ORDER BY attempt_number
                """, String.class);
        assertThat(outcomes).containsExactly("RETRY", "SENT");
    }

    @Test
    void rejectsUnknownMailboxAndMismatchedSenderWithoutTalkingToSmtp() {
        queue.enqueue(new EmailMessage(
                "zelglihof",
                "sender@zelglihof.test",
                "visitor@example.test",
                null,
                "Subject",
                "Body",
                null,
                "missing",
                null));
        queue.enqueue(new EmailMessage(
                "zelglihof",
                "other@zelglihof.test",
                "visitor@example.test",
                null,
                "Subject",
                "Body",
                null,
                "default",
                null));

        worker.accept();
        worker.deliver();

        verify(mailSender, never()).send(any(MimeMessage.class));
        var states = jdbc.queryForList("SELECT status FROM messaging.message ORDER BY recipient", String.class);
        assertThat(states).containsExactly("FAILED", "FAILED");
        var outcomes = jdbc.queryForList("""
                SELECT detail->>'code' FROM messaging.message_attempt ORDER BY detail->>'code'
                """, String.class);
        assertThat(outcomes).containsExactly("INVALID_MAILBOX", "INVALID_SENDER");
    }

    @Test
    void abandonsExpiredLeaseAndDefersTheRetry() {
        var messageId = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update(
                """
                INSERT INTO messaging.message (id, queue_id, site, type, sender, recipient, subject, text,
                    status, attempt_count, available_at, locked_at, requested_at, finished_at, created_at, updated_at, mailbox)
                VALUES (?, ?, 'zelglihof', 'email', 'sender@zelglihof.test', 'visitor@example.test', 'Subject', 'Body',
                    'PROCESSING', 1, NULL, ?, ?, NULL, ?, ?, 'default')
                """,
                messageId,
                UUID.randomUUID(),
                now.minusMinutes(15),
                now.minusMinutes(15),
                now.minusMinutes(15),
                now.minusMinutes(15));
        jdbc.update(
                """
                INSERT INTO messaging.message_attempt (id, message_id, attempt_number, outcome, detail,
                    started_at, finished_at, created_at, updated_at)
                VALUES (?, ?, 1, NULL, NULL, ?, NULL, ?, ?)
                """, UUID.randomUUID(), messageId, now.minusMinutes(15), now.minusMinutes(15), now.minusMinutes(15));

        worker.deliver();

        verify(mailSender, never()).send(any(MimeMessage.class));
        var deferred = jdbc.queryForMap("""
                SELECT status, attempt_count, available_at, locked_at
                FROM messaging.message WHERE id = ?
                """, messageId);
        assertThat(deferred.get("status")).isEqualTo("PENDING");
        assertThat(deferred.get("attempt_count")).isEqualTo(1);
        assertThat(deferred.get("available_at")).isNotNull();
        assertThat(deferred.get("locked_at")).isNull();
        var attempt = jdbc.queryForMap("""
                SELECT outcome, detail->>'code' AS code, finished_at
                FROM messaging.message_attempt WHERE message_id = ?
                """, messageId);
        assertThat(attempt.get("outcome")).isEqualTo("ABANDONED");
        assertThat(attempt.get("code")).isEqualTo("DELIVERY_TIMEOUT");
        assertThat(attempt.get("finished_at")).isNotNull();

        jdbc.update("UPDATE messaging.message SET available_at = now() - interval '1 second' WHERE id = ?", messageId);
        worker.deliver();

        verify(mailSender).send(any(MimeMessage.class));
        assertThat(jdbc.queryForObject("SELECT status FROM messaging.message WHERE id = ?", String.class, messageId))
                .isEqualTo("SENT");
        var outcomes = jdbc.queryForList("""
                SELECT outcome FROM messaging.message_attempt WHERE message_id = ? ORDER BY attempt_number
                """, String.class, messageId);
        assertThat(outcomes).containsExactly("ABANDONED", "SENT");
    }

    @Test
    void messageHistoryDetailAndSummaryRequireStudioAdmin() throws Exception {
        var adminToken = token("messaging-admin", "studio.admin");
        var managerToken = token("messaging-manager", "zelglihof.manage");
        var correlationId = UUID.randomUUID();
        queue.enqueue(validMessage("visitor@example.test", correlationId));
        queue.enqueue(new EmailMessage(
                "zelglihof",
                "sender@zelglihof.test",
                "other@example.test",
                null,
                "Subject",
                "Body",
                null,
                "missing",
                correlationId));
        worker.accept();
        worker.deliver();

        var sentMessageId = jdbc.queryForObject("""
                SELECT id FROM messaging.message WHERE correlation_id = ? AND status = 'SENT'
                """, UUID.class, correlationId);

        mvc.perform(get("/api/v1/studio/messages"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));
        mvc.perform(get("/api/v1/studio/messages").header(HttpHeaders.AUTHORIZATION, "Bearer " + managerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));

        mvc.perform(get("/api/v1/studio/messages")
                        .param("correlationId", correlationId.toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.page.totalElements").value(2));
        mvc.perform(get("/api/v1/studio/messages")
                        .param("correlationId", correlationId.toString())
                        .param("status", "sent")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(sentMessageId.toString()))
                .andExpect(jsonPath("$.content[0].status").value("sent"));
        mvc.perform(get("/api/v1/studio/messages")
                        .param("status", "unknown")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));

        mvc.perform(get("/api/v1/studio/messages/summary")
                        .param("correlationId", correlationId.toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pending").value(0))
                .andExpect(jsonPath("$.processing").value(0))
                .andExpect(jsonPath("$.sent").value(1))
                .andExpect(jsonPath("$.failed").value(1));
        mvc.perform(get("/api/v1/studio/messages/summary").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));

        mvc.perform(get("/api/v1/studio/messages/{id}", sentMessageId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message.id").value(sentMessageId.toString()))
                .andExpect(jsonPath("$.message.status").value("sent"))
                .andExpect(jsonPath("$.attempts.length()").value(1))
                .andExpect(jsonPath("$.attempts[0].outcome").value("sent"));
        mvc.perform(get("/api/v1/studio/messages/{id}", UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
    }

    private EmailMessage validMessage(String recipient, UUID correlationId) {
        return new EmailMessage(
                "zelglihof",
                "sender@zelglihof.test",
                recipient,
                "reply@example.test",
                "Subject",
                "Body",
                "<p>Body</p>",
                "default",
                correlationId);
    }

    private String token(String name, String permission) {
        var accountId = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO identity.account (id, name, email, password_hash, enabled, created_at, updated_at)
                VALUES (?, ?, ?, ?, true, ?, ?)
                """, accountId, name, name + "@example.test", passwords.encode(PASSWORD), now, now);
        jdbc.update("""
                INSERT INTO identity.account_permission (account_id, permission, created_at, updated_at)
                VALUES (?, ?, ?, ?)
                """, accountId, permission, now, now);
        return sessions.create(new SessionCreateRequest(name, PASSWORD)).token();
    }

    private int count(String sql) {
        var value = jdbc.queryForObject(sql, Integer.class);
        return value == null ? 0 : value;
    }
}
