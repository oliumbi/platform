package ch.oliumbi.platform.assets.service;

import ch.oliumbi.platform.assets.api.AssetUsageEntry;
import ch.oliumbi.platform.assets.data.DocumentSlotRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AssetUsageService {
    private final JdbcTemplate jdbc;
    private final DocumentSlotRepository slots;

    public AssetUsageService(JdbcTemplate jdbc, DocumentSlotRepository slots) {
        this.jdbc = jdbc;
        this.slots = slots;
    }

    @Transactional(readOnly = true)
    public List<AssetUsageEntry> imageUsage(String site, UUID imageId) {
        // Usage lookup is scoped to the requested site, matching the legacy
        // per-site usage repositories. A cross-module read-model query on
        // JdbcTemplate avoids leaking site repositories into assets.
        var entries = new ArrayList<AssetUsageEntry>();
        switch (site) {
            case "jublawoma" -> {
                collect(
                        entries,
                        "jublawoma",
                        "jublawoma.promotion",
                        "image",
                        "SELECT id::text, title FROM jublawoma.promotion WHERE image_id = ?",
                        imageId);
                collect(
                        entries,
                        "jublawoma",
                        "jublawoma.story",
                        "image",
                        "SELECT id::text, title FROM jublawoma.story WHERE image_id = ?",
                        imageId);
                collect(
                        entries,
                        "jublawoma",
                        "jublawoma.story",
                        "gallery",
                        "SELECT s.id::text, s.title FROM jublawoma.story_image si JOIN jublawoma.story s ON s.id = si.story_id WHERE si.image_id = ?",
                        imageId);
                collect(
                        entries,
                        "jublawoma",
                        "jublawoma.event",
                        "image",
                        "SELECT id::text, name FROM jublawoma.event WHERE image_id = ?",
                        imageId);
                collect(
                        entries,
                        "jublawoma",
                        "jublawoma.member",
                        "image",
                        "SELECT id::text, name FROM jublawoma.member WHERE image_id = ?",
                        imageId);
            }
            case "unclet" -> {
                collect(
                        entries,
                        "unclet",
                        "unclet.showcase",
                        "image",
                        "SELECT id::text, title FROM unclet.showcase WHERE image_id = ?",
                        imageId);
                collect(
                        entries,
                        "unclet",
                        "unclet.showcase",
                        "gallery",
                        "SELECT s.id::text, s.title FROM unclet.showcase_image si JOIN unclet.showcase s ON s.id = si.showcase_id WHERE si.image_id = ?",
                        imageId);
            }
            case "zelglihof" -> {
                collect(
                        entries,
                        "zelglihof",
                        "zelglihof.promotion",
                        "image",
                        "SELECT id::text, title FROM zelglihof.promotion WHERE image_id = ?",
                        imageId);
                collect(
                        entries,
                        "zelglihof",
                        "zelglihof.article",
                        "image",
                        "SELECT id::text, title FROM zelglihof.article WHERE image_id = ?",
                        imageId);
                collect(
                        entries,
                        "zelglihof",
                        "zelglihof.article",
                        "gallery",
                        "SELECT a.id::text, a.title FROM zelglihof.article_image ai JOIN zelglihof.article a ON a.id = ai.article_id WHERE ai.image_id = ?",
                        imageId);
                collect(
                        entries,
                        "zelglihof",
                        "zelglihof.product",
                        "image",
                        "SELECT id::text, name FROM zelglihof.product WHERE image_id = ?",
                        imageId);
                collect(
                        entries,
                        "zelglihof",
                        "zelglihof.product",
                        "image",
                        "SELECT p.id::text, pv.name FROM zelglihof.product_variant pv JOIN zelglihof.product p ON p.id = pv.product_id WHERE pv.image_id = ?",
                        imageId);
            }
            default -> {
                // Other sites have no content image references in the legacy model.
            }
        }
        return List.copyOf(entries);
    }

    @Transactional(readOnly = true)
    public List<AssetUsageEntry> documentUsage(UUID documentId) {
        return slots.findByDocumentId(documentId).stream()
                .map(slot -> new AssetUsageEntry("jublawoma", "documents", null, slot.getKey(), "document_slot"))
                .toList();
    }

    private void collect(
            List<AssetUsageEntry> entries, String site, String section, String field, String sql, UUID imageId) {
        RowCallbackHandler handler =
                rs -> entries.add(new AssetUsageEntry(site, section, rs.getString(1), rs.getString(2), field));
        jdbc.query(sql, handler, imageId);
    }
}
