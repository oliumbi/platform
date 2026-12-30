package ch.oliumbi.platform.zelglihof.newsletter.subscriber;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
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
class StudioNewsletterIntegrationTest {

    private static final String PASSWORD = "Password123";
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

    @Autowired
    private PasswordEncoder passwords;

    private MockMvc mvc;

    @BeforeEach
    void clean() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        jdbc.update("DELETE FROM queue.message");
        jdbc.update("DELETE FROM messaging.message_attempt");
        jdbc.update("DELETE FROM messaging.message");
        jdbc.update("DELETE FROM studio.notification");
        jdbc.update("DELETE FROM studio.account_notification");
        jdbc.update("DELETE FROM identity.account");
        jdbc.update("DELETE FROM zelglihof.subscriber");
        jdbc.update("DELETE FROM zelglihof.campaign");
    }

    @Test
    void requiresZelglihofManageOrStudioAdmin() throws Exception {
        insertAccount("manager", "manager@example.test", "zelglihof.manage");
        insertAccount("admin", "admin@example.test", "studio.admin");
        insertAccount("outsider", "outsider@example.test");
        var manager = login("manager");
        var admin = login("admin");
        var outsider = login("outsider");

        mvc.perform(get("/api/v1/studio/zelglihof/subscribers"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));
        mvc.perform(get("/api/v1/studio/zelglihof/subscribers").header("Authorization", "Bearer " + outsider))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        mvc.perform(get("/api/v1/studio/zelglihof/subscribers").header("Authorization", "Bearer " + manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray());
        mvc.perform(get("/api/v1/studio/zelglihof/subscribers").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/studio/zelglihof/campaigns").header("Authorization", "Bearer " + manager))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/studio/zelglihof/campaigns").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/studio/zelglihof/campaigns").header("Authorization", "Bearer " + outsider))
                .andExpect(status().isForbidden());
    }

    @Test
    void administersSubscribersListDetailDeleteConfirmationAndUnsubscribe() throws Exception {
        var manager = loginAccount("manager", "manager@example.test", "zelglihof.manage");

        mvc.perform(post("/api/v1/public/zelglihof/newsletter/subscriptions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"alice@example.test","website":""}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("confirmation-sent"));
        var originalUnsubscribe = (String) subscriber("alice@example.test").get("unsubscribe_token");
        jdbc.update("DELETE FROM queue.message");

        mvc.perform(post("/api/v1/studio/zelglihof/subscribers/confirmation-requests")
                        .header("Authorization", "Bearer " + manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"ALICE@Example.Test"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("suppressed"));
        assertThat(count("SELECT count(*) FROM queue.message")).isZero();

        jdbc.update(
                "UPDATE zelglihof.subscriber SET requested_at = now() - interval '6 minutes' WHERE email = 'alice@example.test'");
        mvc.perform(post("/api/v1/studio/zelglihof/subscribers/confirmation-requests")
                        .header("Authorization", "Bearer " + manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"alice@example.test"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("confirmation-sent"));
        var tokens = confirmTokens("alice@example.test");
        assertThat(tokens).hasSize(1);
        var alice = subscriber("alice@example.test");
        assertThat(alice.get("confirmation_token_hash")).isEqualTo(sha256(tokens.getFirst()));
        assertThat(alice.get("unsubscribe_token")).isEqualTo(originalUnsubscribe);
        jdbc.update("DELETE FROM queue.message");

        var now = OffsetDateTime.now();
        var activeId = insertSubscriber("active@example.test", "active", now.minusMinutes(3));
        var unsubscribedId = insertSubscriber("unsubscribed@example.test", "unsubscribed", now.minusMinutes(2));

        mvc.perform(get("/api/v1/studio/zelglihof/subscribers")
                        .header("Authorization", "Bearer " + manager)
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.nextPage").value(1))
                .andExpect(jsonPath("$.items[0].confirmationTokenHash").doesNotExist())
                .andExpect(jsonPath("$.items[0].unsubscribeToken").doesNotExist());

        mvc.perform(get("/api/v1/studio/zelglihof/subscribers")
                        .header("Authorization", "Bearer " + manager)
                        .param("status", "active"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].email").value("active@example.test"));
        mvc.perform(get("/api/v1/studio/zelglihof/subscribers")
                        .header("Authorization", "Bearer " + manager)
                        .param("search", "alice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].email").value("alice@example.test"));
        mvc.perform(get("/api/v1/studio/zelglihof/subscribers")
                        .header("Authorization", "Bearer " + manager)
                        .param("status", "bogus"))
                .andExpect(status().isBadRequest());

        mvc.perform(get("/api/v1/studio/zelglihof/subscribers/{id}", activeId)
                        .header("Authorization", "Bearer " + manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(activeId.toString()))
                .andExpect(jsonPath("$.email").value("active@example.test"))
                .andExpect(jsonPath("$.status").value("active"));
        mvc.perform(get("/api/v1/studio/zelglihof/subscribers/{id}", UUID.randomUUID())
                        .header("Authorization", "Bearer " + manager))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));

        mvc.perform(delete("/api/v1/studio/zelglihof/subscribers/{id}", unsubscribedId)
                        .header("Authorization", "Bearer " + manager))
                .andExpect(status().isNoContent());
        assertThat(count("SELECT count(*) FROM zelglihof.subscriber WHERE id = '" + unsubscribedId + "'"))
                .isZero();
        mvc.perform(delete("/api/v1/studio/zelglihof/subscribers/{id}", unsubscribedId)
                        .header("Authorization", "Bearer " + manager))
                .andExpect(status().isNotFound());

        mvc.perform(post("/api/v1/studio/zelglihof/subscribers/{id}/unsubscribe", activeId)
                        .header("Authorization", "Bearer " + manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("unsubscribed"));
        var active =
                jdbc.queryForMap("SELECT status, unsubscribed_at FROM zelglihof.subscriber WHERE id = ?", activeId);
        assertThat(active.get("status")).isEqualTo("unsubscribed");
        assertThat(active.get("unsubscribed_at")).isNotNull();
        mvc.perform(post("/api/v1/studio/zelglihof/subscribers/{id}/unsubscribe", UUID.randomUUID())
                        .header("Authorization", "Bearer " + manager))
                .andExpect(status().isNotFound());
    }

    @Test
    void subscriberEmailCorrectionFollowsConsentChain() throws Exception {
        var manager = loginAccount("manager", "manager@example.test", "zelglihof.manage");
        var now = OffsetDateTime.now();

        var activeId = insertSubscriber("active@example.test", "active", now.minusMinutes(5));
        var activeBefore = jdbc.queryForMap("SELECT * FROM zelglihof.subscriber WHERE id = ?", activeId);
        var pendingId = insertSubscriber("pending@example.test", "pending", now.minusMinutes(4));
        var pendingBefore = jdbc.queryForMap("SELECT * FROM zelglihof.subscriber WHERE id = ?", pendingId);
        var unsubscribedId = insertSubscriber("unsubscribed@example.test", "unsubscribed", now.minusMinutes(3));
        var unsubscribedBefore = jdbc.queryForMap("SELECT * FROM zelglihof.subscriber WHERE id = ?", unsubscribedId);
        var otherId = insertSubscriber("other@example.test", "active", now.minusMinutes(2));
        jdbc.update("DELETE FROM queue.message");

        mvc.perform(put("/api/v1/studio/zelglihof/subscribers/{id}/email", activeId)
                        .header("Authorization", "Bearer " + manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":" New@Example.TEST "}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("corrected"));
        var correctedActive = subscriber("new@example.test");
        assertThat(correctedActive.get("id")).isEqualTo(activeId);
        assertThat(correctedActive.get("status")).isEqualTo("pending");
        assertThat(correctedActive.get("confirmed_at")).isNull();
        assertThat(correctedActive.get("unsubscribed_at")).isNull();
        assertThat(correctedActive.get("confirmation_token_hash"))
                .isNotEqualTo(activeBefore.get("confirmation_token_hash"));
        assertThat(correctedActive.get("unsubscribe_token")).isEqualTo(activeBefore.get("unsubscribe_token"));
        var activeTokens = confirmTokens("new@example.test");
        assertThat(activeTokens).hasSize(1);
        assertThat(sha256(activeTokens.getFirst())).isEqualTo(correctedActive.get("confirmation_token_hash"));
        jdbc.update("DELETE FROM queue.message");

        mvc.perform(put("/api/v1/studio/zelglihof/subscribers/{id}/email", pendingId)
                        .header("Authorization", "Bearer " + manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"pending2@example.test"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("corrected"));
        var correctedPending = subscriber("pending2@example.test");
        assertThat(correctedPending.get("status")).isEqualTo("pending");
        assertThat(correctedPending.get("confirmation_token_hash"))
                .isNotEqualTo(pendingBefore.get("confirmation_token_hash"));
        assertThat(
                        count(
                                "SELECT count(*) FROM queue.message WHERE recipient = 'pending2@example.test' AND subject = 'Newsletter best\u00e4tigen'"))
                .isEqualTo(1);
        jdbc.update("DELETE FROM queue.message");

        mvc.perform(put("/api/v1/studio/zelglihof/subscribers/{id}/email", unsubscribedId)
                        .header("Authorization", "Bearer " + manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"unsubscribed2@example.test"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("corrected"));
        var correctedUnsubscribed = subscriber("unsubscribed2@example.test");
        assertThat(correctedUnsubscribed.get("status")).isEqualTo("unsubscribed");
        assertThat(correctedUnsubscribed.get("unsubscribed_at")).isNotNull();
        assertThat(correctedUnsubscribed.get("unsubscribe_token"))
                .isEqualTo(unsubscribedBefore.get("unsubscribe_token"));
        assertThat(count("SELECT count(*) FROM queue.message")).isZero();

        mvc.perform(put("/api/v1/studio/zelglihof/subscribers/{id}/email", pendingId)
                        .header("Authorization", "Bearer " + manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"other@example.test"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("conflict"));
        assertThat(subscriber("pending2@example.test").get("id")).isEqualTo(pendingId);
        assertThat(count("SELECT count(*) FROM queue.message")).isZero();

        var sameId = insertSubscriber("same@example.test", "active", now.minusMinutes(1));
        var sameBefore = jdbc.queryForMap(
                "SELECT updated_at, status, confirmation_token_hash FROM zelglihof.subscriber WHERE id = ?", sameId);
        mvc.perform(put("/api/v1/studio/zelglihof/subscribers/{id}/email", sameId)
                        .header("Authorization", "Bearer " + manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"SAME@Example.Test"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("corrected"));
        var sameAfter = jdbc.queryForMap(
                "SELECT updated_at, status, confirmation_token_hash FROM zelglihof.subscriber WHERE id = ?", sameId);
        assertThat(sameAfter).isEqualTo(sameBefore);
        assertThat(count("SELECT count(*) FROM queue.message")).isZero();

        mvc.perform(put("/api/v1/studio/zelglihof/subscribers/{id}/email", UUID.randomUUID())
                        .header("Authorization", "Bearer " + manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"missing@example.test"}
                                """))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/studio/zelglihof/subscribers/{id}/email", sameId)
                        .header("Authorization", "Bearer " + manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"not-an-email"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
    }

    @Test
    void campaignCrudUsesDraftGuardAndUpdatedAtToken() throws Exception {
        var manager = loginAccount("manager", "manager@example.test", "zelglihof.manage");
        var created = mvc.perform(post("/api/v1/studio/zelglihof/campaigns")
                        .header("Authorization", "Bearer " + manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"subject":" Hofpost ","body":" **Neu**\\n\\n- Eier "}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.subject").value("Hofpost"))
                .andExpect(jsonPath("$.status").value("draft"))
                .andExpect(jsonPath("$.recipientCount").value(0))
                .andReturn();
        var id = JsonPath.<String>read(created.getResponse().getContentAsString(), "$.id");
        var updatedAt = JsonPath.<String>read(created.getResponse().getContentAsString(), "$.updatedAt");
        var campaignId = UUID.fromString(id);

        mvc.perform(get("/api/v1/studio/zelglihof/campaigns/{id}", campaignId)
                        .header("Authorization", "Bearer " + manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.body").value("**Neu**\n\n- Eier"));
        mvc.perform(get("/api/v1/studio/zelglihof/campaigns")
                        .header("Authorization", "Bearer " + manager)
                        .param("search", "hof"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1));

        mvc.perform(put("/api/v1/studio/zelglihof/campaigns/{id}", campaignId)
                        .header("Authorization", "Bearer " + manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"subject":"Neu","body":"Neu","updatedAt":"2000-01-01T00:00:00Z"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("conflict.stale"));
        assertThat(jdbc.queryForObject("SELECT subject FROM zelglihof.campaign WHERE id = ?", String.class, campaignId))
                .isEqualTo("Hofpost");

        var updated = mvc.perform(put("/api/v1/studio/zelglihof/campaigns/{id}", campaignId)
                        .header("Authorization", "Bearer " + manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"subject":"Neue Hofpost","body":"Frisches Gemüse","updatedAt":"%s"}
                                """.formatted(updatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subject").value("Neue Hofpost"))
                .andExpect(jsonPath("$.status").value("draft"))
                .andReturn();
        var secondUpdatedAt = JsonPath.<String>read(updated.getResponse().getContentAsString(), "$.updatedAt");
        assertThat(secondUpdatedAt).isNotEqualTo(updatedAt);

        mvc.perform(delete("/api/v1/studio/zelglihof/campaigns/{id}", campaignId)
                        .header("Authorization", "Bearer " + manager))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/studio/zelglihof/campaigns/{id}", campaignId)
                        .header("Authorization", "Bearer " + manager))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(delete("/api/v1/studio/zelglihof/campaigns/{id}", campaignId)
                        .header("Authorization", "Bearer " + manager))
                .andExpect(status().isNotFound());
    }

    @Test
    void campaignSendRefusesStaleDraftAndRecipientLimit() throws Exception {
        var manager = loginAccount("manager", "manager@example.test", "zelglihof.manage");
        var campaignId = createCampaign(manager, "Hofpost", "Neu im Laden");
        var updatedAt = getCampaign(manager, campaignId).updatedAt();

        mvc.perform(post("/api/v1/studio/zelglihof/campaigns/{id}/send", campaignId)
                        .header("Authorization", "Bearer " + manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"updatedAt":"2000-01-01T00:00:00Z"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("stale-draft"))
                .andExpect(jsonPath("$.savedAt").doesNotExist());
        assertThat(campaignStatus(campaignId)).isEqualTo("draft");
        assertThat(count("SELECT count(*) FROM queue.message")).isZero();

        jdbc.update("""
                INSERT INTO zelglihof.subscriber (
                    id, email, status, requested_at, confirmed_at,
                    confirmation_token_hash, unsubscribe_token, created_at, updated_at
                )
                SELECT gen_random_uuid(), 'bulk-' || g || '@example.test', 'active', now(), now(),
                       md5('c' || g), md5('u' || g), now(), now()
                FROM generate_series(1, 501) g
                """);

        mvc.perform(post("/api/v1/studio/zelglihof/campaigns/{id}/send", campaignId)
                        .header("Authorization", "Bearer " + manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"updatedAt":"%s"}
                                """.formatted(updatedAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("too-large"))
                .andExpect(jsonPath("$.count").value(501))
                .andExpect(jsonPath("$.limit").value(500));
        assertThat(campaignStatus(campaignId)).isEqualTo("draft");
        assertThat(count("SELECT recipient_count FROM zelglihof.campaign WHERE id = '" + campaignId + "'"))
                .isZero();
        assertThat(count("SELECT count(*) FROM queue.message")).isZero();
    }

    @Test
    void campaignSendQueuesActiveRecipientsAndLocksQueuedCampaign() throws Exception {
        var manager = loginAccount("manager", "manager@example.test", "zelglihof.manage");
        var now = OffsetDateTime.now();
        insertSubscriber("one@example.test", "active", now.minusMinutes(3));
        insertSubscriber("two@example.test", "active", now.minusMinutes(2));
        insertSubscriber("waiting@example.test", "pending", now.minusMinutes(1));
        insertSubscriber("gone@example.test", "unsubscribed", now.minusMinutes(1));
        var campaignId = createCampaign(manager, "Hofpost", "**Frisch** vom Hof\n\n- Eier");
        var campaign = getCampaign(manager, campaignId);

        mvc.perform(post("/api/v1/studio/zelglihof/campaigns/{id}/send", campaignId)
                        .header("Authorization", "Bearer " + manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"updatedAt":"%s"}
                                """.formatted(campaign.updatedAt())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("queued"))
                .andExpect(jsonPath("$.count").value(2))
                .andExpect(jsonPath("$.savedAt").value(campaign.updatedAt()));

        assertThat(jdbc.queryForMap("SELECT status, recipient_count FROM zelglihof.campaign WHERE id = ?", campaignId))
                .containsEntry("status", "queued")
                .containsEntry("recipient_count", 2);

        var queued = jdbc.query(
                """
                SELECT recipient, sender, reply_to, subject, text, html, mailbox, list_unsubscribe, correlation_id
                FROM queue.message ORDER BY recipient
                """,
                (resultSet, row) -> Map.<String, Object>ofEntries(
                        Map.entry("recipient", resultSet.getString("recipient")),
                        Map.entry("sender", resultSet.getString("sender")),
                        Map.entry("replyTo", resultSet.getString("reply_to")),
                        Map.entry("subject", resultSet.getString("subject")),
                        Map.entry("text", resultSet.getString("text")),
                        Map.entry("html", resultSet.getString("html")),
                        Map.entry("mailbox", resultSet.getString("mailbox")),
                        Map.entry("listUnsubscribe", resultSet.getString("list_unsubscribe")),
                        Map.entry("correlationId", resultSet.getObject("correlation_id", UUID.class))));
        assertThat(queued).hasSize(2);
        assertThat(queued.get(0).get("recipient")).isEqualTo("one@example.test");
        assertThat(queued.get(1).get("recipient")).isEqualTo("two@example.test");
        for (var message : queued) {
            var email = (String) message.get("recipient");
            var token = (String) subscriber(email).get("unsubscribe_token");
            var unsubscribeUrl = "https://zelglihof.test/newsletter/unsubscribe/" + token;
            assertThat(message.get("sender")).isEqualTo("newsletter@zelglihof.test");
            assertThat(message.get("replyTo")).isEqualTo("inbox@zelglihof.test");
            assertThat(message.get("subject")).isEqualTo("Hofpost");
            assertThat(message.get("mailbox")).isEqualTo("zelglihof-newsletter");
            assertThat(message.get("listUnsubscribe")).isEqualTo(unsubscribeUrl);
            assertThat(message.get("correlationId")).isEqualTo(campaignId);
            assertThat((String) message.get("text"))
                    .contains("**Frisch** vom Hof")
                    .contains("Newsletter abbestellen: " + unsubscribeUrl);
            assertThat((String) message.get("html")).contains("style=\"", "Frisch", "<li style=");
        }

        mvc.perform(post("/api/v1/studio/zelglihof/campaigns/{id}/send", campaignId)
                        .header("Authorization", "Bearer " + manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"updatedAt":"%s"}
                                """.formatted(campaign.updatedAt())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        mvc.perform(put("/api/v1/studio/zelglihof/campaigns/{id}", campaignId)
                        .header("Authorization", "Bearer " + manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"subject":"Nope","body":"Nope","updatedAt":"%s"}
                                """.formatted(campaign.updatedAt())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("conflict.stale"));
        mvc.perform(delete("/api/v1/studio/zelglihof/campaigns/{id}", campaignId)
                        .header("Authorization", "Bearer " + manager))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
    }

    @Test
    void campaignTestSendsToActorWithOptionalSubscriberUnsubscribe() throws Exception {
        var manager = loginAccount("manager", "manager@example.test", "zelglihof.manage");
        var campaignId = createCampaign(manager, "Hofpost", "Neue Eier");
        var campaign = getCampaign(manager, campaignId);

        mvc.perform(post("/api/v1/studio/zelglihof/campaigns/{id}/test", campaignId)
                        .header("Authorization", "Bearer " + manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("queued"));
        var testMessage = jdbc.queryForMap("""
                SELECT recipient, sender, reply_to, subject, text, html, mailbox,
                       list_unsubscribe, correlation_id
                FROM queue.message
                """);
        assertThat(testMessage.get("recipient")).isEqualTo("manager@example.test");
        assertThat(testMessage.get("sender")).isEqualTo("newsletter@zelglihof.test");
        assertThat(testMessage.get("reply_to")).isEqualTo("inbox@zelglihof.test");
        assertThat(testMessage.get("subject")).isEqualTo("[Test] Hofpost");
        assertThat(testMessage.get("mailbox")).isEqualTo("zelglihof-newsletter");
        assertThat(testMessage.get("list_unsubscribe")).isNull();
        assertThat(testMessage.get("correlation_id")).isNull();
        assertThat((String) testMessage.get("text")).contains("Neue Eier").contains("Testversand");
        assertThat((String) testMessage.get("html")).contains("Testversand");
        assertThat(campaignStatus(campaignId)).isEqualTo("draft");
        assertThat(campaign.updatedAt())
                .isEqualTo(getCampaign(manager, campaignId).updatedAt());
        jdbc.update("DELETE FROM queue.message");

        var subscriberId = insertSubscriber(
                "manager@example.test", "active", OffsetDateTime.now().minusMinutes(1));
        var token = (String) jdbc.queryForObject(
                "SELECT unsubscribe_token FROM zelglihof.subscriber WHERE id = ?", String.class, subscriberId);
        mvc.perform(post("/api/v1/studio/zelglihof/campaigns/{id}/test", campaignId)
                        .header("Authorization", "Bearer " + manager))
                .andExpect(status().isOk());
        var withUnsubscribe = jdbc.queryForMap("""
                SELECT list_unsubscribe, text, html, correlation_id FROM queue.message
                """);
        var unsubscribeUrl = "https://zelglihof.test/newsletter/unsubscribe/" + token;
        assertThat(withUnsubscribe.get("list_unsubscribe")).isEqualTo(unsubscribeUrl);
        assertThat((String) withUnsubscribe.get("text"))
                .contains("Newsletter abbestellen: " + unsubscribeUrl)
                .doesNotContain("Testversand");
        assertThat((String) withUnsubscribe.get("html")).contains(unsubscribeUrl);
        assertThat(withUnsubscribe.get("correlation_id")).isNull();

        mvc.perform(post("/api/v1/studio/zelglihof/campaigns/{id}/test", UUID.randomUUID())
                        .header("Authorization", "Bearer " + manager))
                .andExpect(status().isNotFound());
    }

    @Test
    void campaignStatusDerivesFromDeliveryProgress() throws Exception {
        var manager = loginAccount("manager", "manager@example.test", "zelglihof.manage");
        var now = OffsetDateTime.now();
        insertSubscriber("recipient@example.test", "active", now.minusMinutes(2));
        var campaignId = createCampaign(manager, "Hofpost", "Neu im Laden");
        var campaign = getCampaign(manager, campaignId);

        mvc.perform(post("/api/v1/studio/zelglihof/campaigns/{id}/send", campaignId)
                        .header("Authorization", "Bearer " + manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"updatedAt":"%s"}
                                """.formatted(campaign.updatedAt())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("queued"));
        assertThat(getCampaign(manager, campaignId).status()).isEqualTo("queued");

        insertMessage(campaignId, "SENT", 1, now, null, now, "recipient@example.test", "Hofpost");
        assertThat(getCampaign(manager, campaignId).status()).isEqualTo("sent");

        jdbc.update("""
                UPDATE messaging.message
                SET status = 'FAILED', attempt_count = 2, finished_at = now(), updated_at = now()
                WHERE correlation_id = ?
                """, campaignId);
        assertThat(getCampaign(manager, campaignId).status()).isEqualTo("failed");

        mvc.perform(get("/api/v1/studio/zelglihof/campaigns")
                        .param("status", "sent")
                        .header("Authorization", "Bearer " + manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));
        mvc.perform(get("/api/v1/studio/zelglihof/campaigns")
                        .param("status", "failed")
                        .header("Authorization", "Bearer " + manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(campaignId.toString()))
                .andExpect(jsonPath("$.items[0].status").value("failed"));
    }

    @Test
    void zeroRecipientAndLegacyQueuedCampaignsStayQueued() throws Exception {
        var manager = loginAccount("manager", "manager@example.test", "zelglihof.manage");
        var campaignId = createCampaign(manager, "Hofpost", "Neu im Laden");
        var campaign = getCampaign(manager, campaignId);
        mvc.perform(post("/api/v1/studio/zelglihof/campaigns/{id}/send", campaignId)
                        .header("Authorization", "Bearer " + manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"updatedAt":"%s"}
                                """.formatted(campaign.updatedAt())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("queued"))
                .andExpect(jsonPath("$.count").value(0));
        assertThat(getCampaign(manager, campaignId).status()).isEqualTo("queued");
        mvc.perform(get("/api/v1/studio/zelglihof/campaigns")
                        .param("status", "queued")
                        .header("Authorization", "Bearer " + manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(campaignId.toString()));

        // Pre-V015 queued rows have recipient_count = 0 and no correlation id.
        var legacyId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO zelglihof.campaign (
                    id, subject, body, status, recipient_count, created_at, updated_at
                )
                VALUES (?, 'Alt', 'Alt', 'queued', 0, now(), now())
                """, legacyId);
        mvc.perform(get("/api/v1/studio/zelglihof/campaigns/{id}", legacyId)
                        .header("Authorization", "Bearer " + manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("queued"));
        mvc.perform(get("/api/v1/studio/zelglihof/campaigns/{id}/delivery", legacyId)
                        .header("Authorization", "Bearer " + manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recipientCount").value(0))
                .andExpect(jsonPath("$.pending").value(0));
    }

    @Test
    void campaignDeliverySummarizesMessagingRowsAndHidesAdminFlagForManagers() throws Exception {
        var manager = loginAccount("manager", "manager@example.test", "zelglihof.manage");
        var admin = loginAccount("admin", "admin@example.test", "studio.admin");
        var campaignId = createCampaign(manager, "Hofpost", "Neue Eier");
        jdbc.update("UPDATE zelglihof.campaign SET recipient_count = 5 WHERE id = ?", campaignId);
        var now = OffsetDateTime.now();
        var failedId = UUID.randomUUID();
        insertMessage(campaignId, "PENDING", 0, now, null, null, "pending@example.test", "Hofpost");
        insertMessage(campaignId, "PROCESSING", 1, now, now, null, "processing@example.test", "Hofpost");
        insertMessage(campaignId, "SENT", 1, now, null, now, "sent@example.test", "Hofpost");
        insertMessageWithId(failedId, campaignId, "FAILED", 2, now, null, now, "failed@example.test", "Hofpost");

        mvc.perform(get("/api/v1/studio/zelglihof/campaigns/{id}/delivery", campaignId)
                        .header("Authorization", "Bearer " + manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recipientCount").value(5))
                .andExpect(jsonPath("$.sent").value(1))
                .andExpect(jsonPath("$.failed").value(1))
                .andExpect(jsonPath("$.pending").value(3))
                .andExpect(jsonPath("$.failedMessages.length()").value(1))
                .andExpect(jsonPath("$.failedMessages[0].id").value(failedId.toString()))
                .andExpect(jsonPath("$.failedMessages[0].recipient").value("failed@example.test"))
                .andExpect(jsonPath("$.failedMessages[0].subject").value("Hofpost"))
                .andExpect(jsonPath("$.failedMessages[0].attemptCount").value(2))
                .andExpect(jsonPath("$.failedMessages[0].finishedAt").isNotEmpty())
                .andExpect(jsonPath("$.canViewMessages").value(false));

        mvc.perform(get("/api/v1/studio/zelglihof/campaigns/{id}/delivery", campaignId)
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canViewMessages").value(true));

        mvc.perform(get("/api/v1/studio/zelglihof/campaigns/{id}/delivery", UUID.randomUUID())
                        .header("Authorization", "Bearer " + manager))
                .andExpect(status().isNotFound());

        // After retention deletes all message rows, the campaign reverts to the
        // documented queued fallback but delivery must not report all recipients
        // as pending.
        jdbc.update("UPDATE zelglihof.campaign SET status = 'queued', recipient_count = 5 WHERE id = ?", campaignId);
        jdbc.update("DELETE FROM messaging.message WHERE correlation_id = ?", campaignId);
        mvc.perform(get("/api/v1/studio/zelglihof/campaigns/{id}", campaignId)
                        .header("Authorization", "Bearer " + manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("queued"));
        mvc.perform(get("/api/v1/studio/zelglihof/campaigns/{id}/delivery", campaignId)
                        .header("Authorization", "Bearer " + manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recipientCount").value(5))
                .andExpect(jsonPath("$.sent").value(0))
                .andExpect(jsonPath("$.failed").value(0))
                .andExpect(jsonPath("$.pending").value(0));
    }

    private UUID insertAccount(String name, String email, String... permissions) {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO identity.account (id, name, email, password_hash, enabled, created_at, updated_at)
                VALUES (?, ?, ?, ?, true, ?, ?)
                """, id, name, email, passwords.encode(PASSWORD), now, now);
        for (var permission : permissions) {
            jdbc.update("""
                    INSERT INTO identity.account_permission (account_id, permission, created_at, updated_at)
                    VALUES (?, ?, ?, ?)
                    """, id, permission, now, now);
        }
        return id;
    }

    private String loginAccount(String name, String email, String... permissions) throws Exception {
        insertAccount(name, email, permissions);
        return login(name);
    }

    private String login(String name) throws Exception {
        var result = mvc.perform(post("/api/v1/auth/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s","password":"%s"}
                                """.formatted(name, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }

    private UUID insertSubscriber(String email, String status, OffsetDateTime createdAt) {
        var id = UUID.randomUUID();
        var confirmedAt = "active".equals(status) ? createdAt : null;
        var unsubscribedAt = "unsubscribed".equals(status) ? createdAt : null;
        jdbc.update(
                """
                INSERT INTO zelglihof.subscriber (
                    id, email, status, requested_at, confirmed_at, unsubscribed_at,
                    confirmation_token_hash, unsubscribe_token, created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                id,
                email,
                status,
                createdAt,
                confirmedAt,
                unsubscribedAt,
                NewsletterTokens.hash(NewsletterTokens.newToken()),
                NewsletterTokens.newToken(),
                createdAt,
                createdAt);
        return id;
    }

    private UUID createCampaign(String token, String subject, String body) throws Exception {
        var result = mvc.perform(post("/api/v1/studio/zelglihof/campaigns")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"subject":"%s","body":"%s"}
                                """.formatted(escapeJson(subject), escapeJson(body))))
                .andExpect(status().isCreated())
                .andReturn();
        return UUID.fromString(JsonPath.read(result.getResponse().getContentAsString(), "$.id"));
    }

    private static String escapeJson(String value) {
        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }

    private CampaignRow getCampaign(String token, UUID id) throws Exception {
        var result = mvc.perform(
                        get("/api/v1/studio/zelglihof/campaigns/{id}", id).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        var json = result.getResponse().getContentAsString();
        return new CampaignRow(JsonPath.<String>read(json, "$.status"), JsonPath.<String>read(json, "$.updatedAt"));
    }

    private String campaignStatus(UUID id) {
        return jdbc.queryForObject("SELECT status FROM zelglihof.campaign WHERE id = ?", String.class, id);
    }

    private void insertMessage(
            UUID campaignId,
            String status,
            int attemptCount,
            OffsetDateTime now,
            OffsetDateTime lockedAt,
            OffsetDateTime finishedAt,
            String recipient,
            String subject) {
        insertMessageWithId(
                UUID.randomUUID(), campaignId, status, attemptCount, now, lockedAt, finishedAt, recipient, subject);
    }

    private void insertMessageWithId(
            UUID id,
            UUID campaignId,
            String status,
            int attemptCount,
            OffsetDateTime now,
            OffsetDateTime lockedAt,
            OffsetDateTime finishedAt,
            String recipient,
            String subject) {
        var availableAt = "PENDING".equals(status) ? now : null;
        jdbc.update(
                """
                INSERT INTO messaging.message (
                    id, queue_id, site, type, sender, recipient, reply_to, subject, text, html,
                    list_unsubscribe, mailbox, correlation_id, status, attempt_count,
                    available_at, locked_at, requested_at, finished_at, created_at, updated_at
                )
                VALUES (?, ?, 'zelglihof', 'email', 'newsletter@zelglihof.test', ?, 'inbox@zelglihof.test',
                        ?, 'Body', '<p>Body</p>', NULL, 'zelglihof-newsletter', ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                id,
                UUID.randomUUID(),
                recipient,
                subject,
                campaignId,
                status,
                attemptCount,
                availableAt,
                lockedAt,
                now,
                finishedAt,
                now,
                now);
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

    private record CampaignRow(String status, String updatedAt) {}
}
