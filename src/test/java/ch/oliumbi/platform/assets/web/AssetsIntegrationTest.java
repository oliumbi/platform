package ch.oliumbi.platform.assets.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.assets.data.ImageRepository;
import com.jayway.jsonpath.JsonPath;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockPart;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class AssetsIntegrationTest {

    private static final String PASSWORD = "Password123";
    private static final Path STORAGE = createStorage();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("PLATFORM_TEST_JDBC_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("PLATFORM_TEST_DATABASE_USER"));
        registry.add("spring.datasource.password", () -> System.getenv("PLATFORM_TEST_DATABASE_PASSWORD"));
        registry.add("assets.storage-root", () -> STORAGE.toString());
    }

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private PasswordEncoder passwords;

    @Autowired
    private ch.oliumbi.platform.identity.api.SessionService sessions;

    private MockMvc mvc;

    @BeforeEach
    void clean() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean(ch.oliumbi.platform.shared.web.ApiHeadersFilter.class))
                .build();
        jdbc.update("DELETE FROM jublawoma.document_slot");
        jdbc.update("DELETE FROM jublawoma.story_image");
        jdbc.update("DELETE FROM jublawoma.story");
        jdbc.update("DELETE FROM jublawoma.promotion");
        jdbc.update("DELETE FROM jublawoma.event");
        jdbc.update("DELETE FROM jublawoma.member");
        jdbc.update("DELETE FROM jublawoma.donation_commitment");
        jdbc.update("DELETE FROM jublawoma.donation_item");
        jdbc.update("DELETE FROM jublawoma.donation");
        jdbc.update("DELETE FROM unclet.showcase_image");
        jdbc.update("DELETE FROM unclet.showcase");
        jdbc.update("DELETE FROM zelglihof.product_reservation");
        jdbc.update("DELETE FROM zelglihof.product_variant");
        jdbc.update("DELETE FROM zelglihof.product");
        jdbc.update("DELETE FROM zelglihof.article_image");
        jdbc.update("DELETE FROM zelglihof.article");
        jdbc.update("DELETE FROM zelglihof.promotion");
        jdbc.update("DELETE FROM assets.image_variant");
        jdbc.update("DELETE FROM assets.image");
        jdbc.update("DELETE FROM assets.document");
        jdbc.update("DELETE FROM identity.account");
    }

    @Test
    void uploadsImagesAndServesOnlyPublicVariantsWithAltMeta() throws Exception {
        var token = token("manager", "jublawoma.manage");

        var upload = mvc.perform(multipart(HttpMethod.POST, "/api/v1/studio/assets/images")
                        .file(imageFile("photo.jpg", jpeg()))
                        .part(jsonPart("metadata", "{\"visible\":true,\"alt\":\"  Hof im Abendlicht  \"}"))
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.image.site").value("jublawoma"))
                .andExpect(jsonPath("$.image.visible").value(true))
                .andExpect(jsonPath("$.image.alt").value("Hof im Abendlicht"))
                .andExpect(jsonPath("$.variants.length()").value(7))
                .andExpect(jsonPath("$.variants[0].size").value("master"))
                .andReturn();
        var imageId = UUID.fromString(JsonPath.read(upload.getResponse().getContentAsString(), "$.image.id"));

        mvc.perform(get("/api/v1/public/assets/images/" + imageId).param("size", "xl"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "public, max-age=604800, immutable, must-revalidate"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().exists("ETag"))
                .andExpect(content().contentType(MediaType.IMAGE_JPEG));

        var etag = mvc.perform(get("/api/v1/public/assets/images/" + imageId).param("size", "xl"))
                .andReturn()
                .getResponse()
                .getHeader("ETag");
        mvc.perform(get("/api/v1/public/assets/images/" + imageId)
                        .param("size", "xl")
                        .header(HttpHeaders.IF_NONE_MATCH, etag))
                .andExpect(status().isNotModified());

        mvc.perform(get("/api/v1/public/assets/images/" + imageId).param("size", "master"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("asset.unsupported_size"));

        mvc.perform(get("/api/v1/public/assets/image-meta")
                        .param("ids", imageId.toString(), UUID.randomUUID().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(imageId.toString()))
                .andExpect(jsonPath("$[0].alt").value("Hof im Abendlicht"));

        mvc.perform(get("/api/v1/studio/assets/images/" + imageId)
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.variants.length()").value(7));
        mvc.perform(get("/api/v1/public/assets/image-meta").param("ids", imageId.toString()))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        mvc.perform(get("/api/v1/studio/assets/images")
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    void usageIsScopedToTheRequestedSite() throws Exception {
        var zelglihofToken = token("zelglihof-manager", "zelglihof.manage");
        var upload = mvc.perform(multipart(HttpMethod.POST, "/api/v1/studio/assets/images")
                        .file(imageFile("photo.jpg", jpeg()))
                        .part(jsonPart("metadata", "{\"visible\":true,\"alt\":\"Hof\"}"))
                        .param("site", "zelglihof")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + zelglihofToken))
                .andExpect(status().isCreated())
                .andReturn();
        var imageId = UUID.fromString(JsonPath.read(upload.getResponse().getContentAsString(), "$.image.id"));
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO zelglihof.promotion (id, title, description, link, image_id, starts_at, ends_at, created_at, updated_at)
                VALUES (?, 'Hofaktion', 'Description', 'https://example.test', ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), imageId, now.minusDays(1), now.plusDays(1), now, now);

        mvc.perform(get("/api/v1/studio/assets/images/" + imageId + "/usage")
                        .param("site", "zelglihof")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + zelglihofToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].label").value("Hofaktion"));

        var jublawomaToken = token("jublawoma-manager", "jublawoma.manage");
        mvc.perform(get("/api/v1/studio/assets/images/" + imageId + "/usage")
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jublawomaToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void duplicateDocumentSlugReturnsConflictAndUnknownSlotKeyIsRejected() throws Exception {
        var token = token("manager", "jublawoma.manage");
        uploadDocument(token, "guide", true);
        mvc.perform(multipart(HttpMethod.POST, "/api/v1/studio/assets/documents")
                        .file(new MockMultipartFile("file", "other.pdf", MediaType.APPLICATION_PDF_VALUE, pdf()))
                        .part(jsonPart("metadata", "{\"slug\":\"guide\",\"visible\":true}"))
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        mvc.perform(post("/api/v1/studio/assets/document-slots/arbitrary-slot")
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documentId\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
    }

    @Test
    void altVisibilitySearchAndPublicVisibilityStayConsistent() throws Exception {
        var token = token("manager", "jublawoma.manage");
        var imageId = uploadImage(token, true, "Old alt");

        mvc.perform(patch("/api/v1/studio/assets/images/" + imageId)
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"alt\":\"  Abendlicht  \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alt").value("Abendlicht"));

        mvc.perform(get("/api/v1/studio/assets/images")
                        .param("site", "jublawoma")
                        .param("search", "abend")
                        .param("visible", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(imageId.toString()));

        mvc.perform(patch("/api/v1/studio/assets/images/" + imageId + "/visibility")
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"visible\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visible").value(false));

        mvc.perform(get("/api/v1/public/assets/images/" + imageId).param("size", "xl"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"));
        mvc.perform(get("/api/v1/public/assets/image-meta").param("ids", imageId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/v1/studio/assets/images/" + imageId + "/content")
                        .param("site", "jublawoma")
                        .param("size", "master")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "private, max-age=300, must-revalidate"));

        mvc.perform(patch("/api/v1/studio/assets/images/" + imageId + "/visibility")
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"visible\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visible").value(true));
        mvc.perform(get("/api/v1/public/assets/image-meta").param("ids", imageId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].alt").value("Abendlicht"));
    }

    @Test
    void deletionIsBlockedWhileContentReferencesTheImage() throws Exception {
        var token = token("manager", "jublawoma.manage");
        var imageId = uploadImage(token, true, "Used");
        var now = OffsetDateTime.now();
        var promotionId = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO jublawoma.promotion (id, title, description, link, image_id, starts_at, ends_at, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                promotionId,
                "Promotion",
                "Description",
                "https://example.test",
                imageId,
                now.minusDays(1),
                now.plusDays(1),
                now,
                now);

        mvc.perform(get("/api/v1/studio/assets/images/" + imageId + "/usage")
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].site").value("jublawoma"))
                .andExpect(jsonPath("$[0].section").value("jublawoma.promotion"))
                .andExpect(jsonPath("$[0].recordId").value(promotionId.toString()))
                .andExpect(jsonPath("$[0].label").value("Promotion"))
                .andExpect(jsonPath("$[0].field").value("image"));

        mvc.perform(delete("/api/v1/studio/assets/images/" + imageId)
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("asset.in_use"));
        mvc.perform(get("/api/v1/studio/assets/images/" + imageId)
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());

        jdbc.update("UPDATE jublawoma.promotion SET image_id = NULL WHERE id = ?", promotionId);
        mvc.perform(delete("/api/v1/studio/assets/images/" + imageId)
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/studio/assets/images/" + imageId)
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void uploadsDocumentsAssignsSlotsAndGuardsDeletion() throws Exception {
        var token = token("manager", "jublawoma.manage");
        var documentId = uploadDocument(token, "guide", true);

        mvc.perform(get("/api/v1/studio/assets/documents")
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].slug").value("guide"));
        mvc.perform(get("/api/v1/studio/assets/documents/" + documentId)
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.filename").value("guide.pdf"))
                .andExpect(jsonPath("$.visible").value(true));

        mvc.perform(get("/api/v1/public/assets/documents/" + documentId))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "public, no-cache"))
                .andExpect(header().exists("ETag"))
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));
        mvc.perform(get("/api/v1/studio/assets/documents/" + documentId + "/content")
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "private, no-store"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"guide.pdf\""));

        mvc.perform(post("/api/v1/studio/assets/document-slots/join-registration")
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documentId\":\"" + documentId + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.key").value("join-registration"))
                .andExpect(jsonPath("$.documentId").value(documentId.toString()));

        mvc.perform(get("/api/v1/studio/assets/document-slots")
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mvc.perform(get("/api/v1/public/jublawoma/documents/join-registration"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));

        mvc.perform(patch("/api/v1/studio/assets/documents/" + documentId + "/visibility")
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"visible\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visible").value(false));
        mvc.perform(get("/api/v1/public/assets/documents/" + documentId)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/public/jublawoma/documents/join-registration")).andExpect(status().isGone());
        mvc.perform(post("/api/v1/studio/assets/document-slots/events-calendar")
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documentId\":\"" + documentId + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("asset.document_not_public"));

        mvc.perform(get("/api/v1/studio/assets/documents/" + documentId + "/usage")
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].field").value("document_slot"))
                .andExpect(jsonPath("$[0].label").value("join-registration"));
        mvc.perform(delete("/api/v1/studio/assets/documents/" + documentId)
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("asset.in_use"));

        mvc.perform(delete("/api/v1/studio/assets/document-slots/join-registration")
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documentId").doesNotExist());
        mvc.perform(delete("/api/v1/studio/assets/documents/" + documentId)
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
    }

    @Test
    void rejectsNonPdfDocumentsAndInvalidUploads() throws Exception {
        var token = token("manager", "jublawoma.manage");
        mvc.perform(multipart(HttpMethod.POST, "/api/v1/studio/assets/documents")
                        .file(new MockMultipartFile(
                                "file",
                                "guide.pdf",
                                MediaType.APPLICATION_PDF_VALUE,
                                "not a pdf".getBytes(StandardCharsets.US_ASCII)))
                        .part(jsonPart("metadata", "{\"slug\":\"guide\",\"visible\":true}"))
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.error.code").value("asset.unsupported_media_type"));

        mvc.perform(multipart(HttpMethod.POST, "/api/v1/studio/assets/images")
                        .file(new MockMultipartFile(
                                "file",
                                "photo.jpg",
                                MediaType.IMAGE_JPEG_VALUE,
                                "not an image".getBytes(StandardCharsets.US_ASCII)))
                        .part(jsonPart("metadata", "{\"visible\":true,\"alt\":\"\"}"))
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.error.code").value("asset.unsupported_media_type"));
    }

    @Test
    void adminEndpointsRequireASessionWithSiteOrAdminPermission() throws Exception {
        mvc.perform(get("/api/v1/studio/assets/images").param("site", "jublawoma"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));
        mvc.perform(get("/api/v1/studio/assets/images")
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer wrong-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("auth.unauthorized"));

        var uncletToken = token("unclet-manager", "unclet.manage");
        mvc.perform(get("/api/v1/studio/assets/images")
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + uncletToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));

        var siteToken = token("jublawoma-manager", "jublawoma.manage");
        mvc.perform(get("/api/v1/studio/assets/images")
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + siteToken))
                .andExpect(status().isOk());

        var adminToken = token("admin", "studio.admin");
        mvc.perform(get("/api/v1/studio/assets/images")
                        .param("site", "unclet")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/studio/assets/images")
                        .param("site", " jublawoma ")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + siteToken))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/studio/assets/images")
                        .param("site", "x".repeat(101))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(get("/api/v1/studio/assets/images").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
        mvc.perform(get("/api/v1/studio/assets/images").header(HttpHeaders.AUTHORIZATION, "Bearer " + siteToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("auth.forbidden"));
        mvc.perform(get("/api/v1/public/assets/image-meta")
                        .param("ids", UUID.randomUUID().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void legacyAssetsServicePublicMetadataStillWorks() {
        var publicId = insertImageRow("Public alt", true);
        var privateId = insertImageRow("Private alt", false);
        var service = new AssetsService(jdbcRepository());

        assertThat(service.publicImages(java.util.List.of(publicId, privateId))).containsOnlyKeys(publicId);
    }

    private ImageRepository jdbcRepository() {
        return context.getBean(ImageRepository.class);
    }

    private UUID uploadImage(String token, boolean visible, String alt) throws Exception {
        var upload = mvc.perform(multipart(HttpMethod.POST, "/api/v1/studio/assets/images")
                        .file(imageFile("photo.jpg", jpeg()))
                        .part(jsonPart("metadata", "{\"visible\":" + visible + ",\"alt\":\"" + alt + "\"}"))
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn();
        return UUID.fromString(JsonPath.read(upload.getResponse().getContentAsString(), "$.image.id"));
    }

    private UUID uploadDocument(String token, String slug, boolean visible) throws Exception {
        var upload = mvc.perform(multipart(HttpMethod.POST, "/api/v1/studio/assets/documents")
                        .file(new MockMultipartFile("file", slug + ".pdf", MediaType.APPLICATION_PDF_VALUE, pdf()))
                        .part(jsonPart("metadata", "{\"slug\":\"" + slug + "\",\"visible\":" + visible + "}"))
                        .param("site", "jublawoma")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value(slug))
                .andExpect(jsonPath("$.filename").value(slug + ".pdf"))
                .andReturn();
        return UUID.fromString(JsonPath.read(upload.getResponse().getContentAsString(), "$.id"));
    }

    private String token(String name, String... permissions) {
        var accountId = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO identity.account (id, name, email, password_hash, enabled, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, accountId, name, name + "@example.test", passwords.encode(PASSWORD), true, now, now);
        for (var permission : permissions) {
            jdbc.update("""
                    INSERT INTO identity.account_permission (account_id, permission, created_at, updated_at)
                    VALUES (?, ?, ?, ?)
                    """, accountId, permission, now, now);
        }
        return sessions.create(new ch.oliumbi.platform.identity.api.SessionCreateRequest(name, PASSWORD))
                .token();
    }

    private UUID insertImageRow(String alt, boolean visible) {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO assets.image (id, site, "public", alt, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, id, "jublawoma", visible, alt, now, now);
        return id;
    }

    private static MockMultipartFile imageFile(String name, byte[] bytes) {
        return new MockMultipartFile("file", name, MediaType.IMAGE_JPEG_VALUE, bytes);
    }

    private static MockPart jsonPart(String name, String json) {
        var part = new MockPart(name, json.getBytes(StandardCharsets.UTF_8));
        part.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        return part;
    }

    private static byte[] jpeg() throws IOException {
        var image = new BufferedImage(64, 48, BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        try {
            graphics.setColor(Color.RED);
            graphics.fillRect(0, 0, 32, 48);
            graphics.setColor(Color.BLUE);
            graphics.fillRect(32, 0, 32, 48);
        } finally {
            graphics.dispose();
        }
        var output = new ByteArrayOutputStream();
        if (!ImageIO.write(image, "jpg", output)) {
            throw new IllegalStateException("JPEG writer unavailable");
        }
        return output.toByteArray();
    }

    private static byte[] pdf() {
        return "%PDF-1.4\n1 0 obj\n<< /Type /Catalog >>\nendobj\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
    }

    private static Path createStorage() {
        try {
            return Files.createTempDirectory("platform-assets-test-");
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
