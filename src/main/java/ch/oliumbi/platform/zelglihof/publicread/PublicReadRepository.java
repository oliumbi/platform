package ch.oliumbi.platform.zelglihof.publicread;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PublicReadRepository {

    private final JdbcTemplate jdbc;

    public PublicReadRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<ProductRow> products(int page, int size) {
        return jdbc.query(
                """
                SELECT id, name, description, body, image_id, visible, reservable,
                       starts_at, ends_at, created_at, updated_at,
                       (starts_at IS NULL OR starts_at <= now())
                           AND (ends_at IS NULL OR ends_at >= now()) AS window_open
                FROM zelglihof.product
                WHERE visible = true AND archived_at IS NULL
                ORDER BY created_at DESC, id ASC
                LIMIT ? OFFSET ?
                """,
                (resultSet, row) -> new ProductRow(
                        resultSet.getObject("id", UUID.class),
                        resultSet.getString("name"),
                        resultSet.getString("description"),
                        resultSet.getString("body"),
                        resultSet.getObject("image_id", UUID.class),
                        resultSet.getBoolean("visible"),
                        resultSet.getBoolean("reservable"),
                        ZelglihofTimes.instant(resultSet, "starts_at"),
                        ZelglihofTimes.instant(resultSet, "ends_at"),
                        ZelglihofTimes.instant(resultSet, "created_at"),
                        ZelglihofTimes.instant(resultSet, "updated_at"),
                        resultSet.getBoolean("window_open")),
                size + 1,
                page * size);
    }

    public ProductRow product(UUID id) {
        var rows = jdbc.query(
                """
                SELECT id, name, description, body, image_id, visible, reservable,
                       starts_at, ends_at, created_at, updated_at,
                       (starts_at IS NULL OR starts_at <= now())
                           AND (ends_at IS NULL OR ends_at >= now()) AS window_open
                FROM zelglihof.product
                WHERE id = ? AND visible = true AND archived_at IS NULL
                LIMIT 1
                """,
                (resultSet, row) -> new ProductRow(
                        resultSet.getObject("id", UUID.class),
                        resultSet.getString("name"),
                        resultSet.getString("description"),
                        resultSet.getString("body"),
                        resultSet.getObject("image_id", UUID.class),
                        resultSet.getBoolean("visible"),
                        resultSet.getBoolean("reservable"),
                        ZelglihofTimes.instant(resultSet, "starts_at"),
                        ZelglihofTimes.instant(resultSet, "ends_at"),
                        ZelglihofTimes.instant(resultSet, "created_at"),
                        ZelglihofTimes.instant(resultSet, "updated_at"),
                        resultSet.getBoolean("window_open")),
                id);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    public Map<UUID, List<VariantRow>> variants(List<UUID> productIds) {
        if (productIds.isEmpty()) {
            return Map.of();
        }
        var placeholders = String.join(",", productIds.stream().map(id -> "?").toList());
        var sql = """
                SELECT id, product_id, name, description, image_id, price, quantity, created_at, updated_at
                FROM zelglihof.product_variant
                WHERE archived_at IS NULL AND product_id IN (%s)
                ORDER BY created_at ASC, id ASC
                """.formatted(placeholders);
        var byProduct = new LinkedHashMap<UUID, List<VariantRow>>();
        jdbc.query(
                sql,
                resultSet -> {
                    var variant = new VariantRow(
                            resultSet.getObject("id", UUID.class),
                            resultSet.getObject("product_id", UUID.class),
                            resultSet.getString("name"),
                            resultSet.getString("description"),
                            resultSet.getObject("image_id", UUID.class),
                            resultSet.getString("price"),
                            resultSet.getObject("quantity", Integer.class),
                            ZelglihofTimes.instant(resultSet, "created_at"),
                            ZelglihofTimes.instant(resultSet, "updated_at"));
                    byProduct
                            .computeIfAbsent(variant.productId(), key -> new ArrayList<>())
                            .add(variant);
                },
                productIds.toArray());
        return byProduct;
    }

    public List<PromotionRow> promotions(int page, int size) {
        return jdbc.query(
                """
                SELECT id, title, description, link, image_id, starts_at, ends_at
                FROM zelglihof.promotion
                WHERE starts_at <= now() AND ends_at >= now()
                ORDER BY created_at DESC, id ASC
                LIMIT ? OFFSET ?
                """,
                (resultSet, row) -> new PromotionRow(
                        resultSet.getObject("id", UUID.class),
                        resultSet.getString("title"),
                        resultSet.getString("description"),
                        resultSet.getString("link"),
                        resultSet.getObject("image_id", UUID.class),
                        ZelglihofTimes.instant(resultSet, "starts_at"),
                        ZelglihofTimes.instant(resultSet, "ends_at")),
                size + 1,
                page * size);
    }

    public List<ArticleRow> articles(int page, int size) {
        return jdbc.query("""
                SELECT id, slug, title, description, image_id, body, published_on
                FROM zelglihof.article
                WHERE published = true AND published_on <= current_date
                ORDER BY created_at DESC, id ASC
                LIMIT ? OFFSET ?
                """, (resultSet, row) -> articleRow(resultSet), size + 1, page * size);
    }

    public ArticleRow article(String slug) {
        var rows = jdbc.query("""
                SELECT id, slug, title, description, image_id, body, published_on
                FROM zelglihof.article
                WHERE slug = ? AND published = true AND published_on <= current_date
                LIMIT 1
                """, (resultSet, row) -> articleRow(resultSet), slug);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    public List<ArticleImageRow> articleImages(UUID articleId) {
        return jdbc.query(
                """
                SELECT image_id, description
                FROM zelglihof.article_image
                WHERE article_id = ?
                ORDER BY created_at ASC, image_id ASC
                """,
                (resultSet, row) -> new ArticleImageRow(
                        resultSet.getObject("image_id", UUID.class), resultSet.getString("description")),
                articleId);
    }

    private static ArticleRow articleRow(java.sql.ResultSet resultSet) throws java.sql.SQLException {
        return new ArticleRow(
                resultSet.getObject("id", UUID.class),
                resultSet.getString("slug"),
                resultSet.getString("title"),
                resultSet.getString("description"),
                resultSet.getObject("image_id", UUID.class),
                resultSet.getString("body"),
                resultSet.getObject("published_on", LocalDate.class));
    }

    public record ProductRow(
            UUID id,
            String name,
            String description,
            String body,
            UUID imageId,
            boolean visible,
            boolean reservable,
            Instant startsAt,
            Instant endsAt,
            Instant createdAt,
            Instant updatedAt,
            boolean windowOpen) {}

    public record VariantRow(
            UUID id,
            UUID productId,
            String name,
            String description,
            UUID imageId,
            String price,
            Integer quantity,
            Instant createdAt,
            Instant updatedAt) {}

    public record PromotionRow(
            UUID id, String title, String description, String link, UUID imageId, Instant startsAt, Instant endsAt) {}

    public record ArticleRow(
            UUID id, String slug, String title, String description, UUID imageId, String body, LocalDate publishedOn) {}

    public record ArticleImageRow(UUID imageId, String description) {}
}
