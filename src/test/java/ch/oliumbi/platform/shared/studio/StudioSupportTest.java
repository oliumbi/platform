package ch.oliumbi.platform.shared.studio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.oliumbi.platform.shared.web.ApiException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;

class StudioSupportTest {

    private static final Map<String, String> SORTS = Map.of("name", "name", "createdAt", "createdAt", "id", "id");

    @Test
    void pageSpecAppliesDefaultsAndValidSortAndSearch() {
        var spec = StudioSupport.page(null, null, "  brot ", "name,asc", SORTS, "createdAt", true, "id ASC");

        assertThat(spec.page()).isZero();
        assertThat(spec.size()).isEqualTo(30);
        assertThat(spec.search()).isEqualTo("brot");
        assertThat(spec.orderBy()).isEqualTo("name ASC, id ASC");
        assertThat(StudioSupport.page("2", "5", null, "name,desc", SORTS, "createdAt", true, null)
                        .orderBy())
                .isEqualTo("name DESC");
        assertThat(StudioSupport.page("0", "10", "", "createdAt", SORTS, "createdAt", false, "id ASC")
                        .orderBy())
                .isEqualTo("createdAt ASC, id ASC");
        assertThat(StudioSupport.page("0", "30", "x".repeat(240), null, SORTS, "createdAt", true, null)
                        .search())
                .hasSize(240);
        assertThat(StudioSupport.page("0", "30", null, "name,", SORTS, "createdAt", true, null)
                        .orderBy())
                .isEqualTo("name DESC");
        assertThat(StudioSupport.pageRequest("1", "20", "name,desc", SORTS, "createdAt", true, "id"))
                .satisfies(request -> {
                    assertThat(request.getPageNumber()).isEqualTo(1);
                    assertThat(request.getPageSize()).isEqualTo(20);
                    assertThat(request.getSort()).isEqualTo(Sort.by(Sort.Order.desc("name"), Sort.Order.asc("id")));
                });
        assertThat(StudioSupport.pageRequest("0", "30", null, SORTS, "createdAt", true, "id.articleId,id.imageId")
                        .getSort())
                .isEqualTo(Sort.by(
                        Sort.Order.desc("createdAt"), Sort.Order.asc("id.articleId"), Sort.Order.asc("id.imageId")));
        assertThat(StudioSupport.pageRequest(null, null, null, SORTS, "createdAt", true, null)
                        .getSort())
                .isEqualTo(Sort.by(Sort.Order.desc("createdAt")));
        assertThat(StudioSupport.pageRequest("0", "100", null, SORTS, "createdAt", true, null)
                        .getPageSize())
                .isEqualTo(100);
        assertThat(StudioSupport.pageRequest("0", "30", "name,", SORTS, "createdAt", true, null)
                        .getSort())
                .isEqualTo(Sort.by(Sort.Order.desc("name")));
    }

    @Test
    void pageAndSearchValidationRejectInvalidInput() {
        assertValidation(
                () -> StudioSupport.page("-1", "30", null, null, SORTS, "createdAt", true, null),
                "page must not be negative");
        assertValidation(
                () -> StudioSupport.page("x", "30", null, null, SORTS, "createdAt", true, null), "Invalid page");
        assertValidation(
                () -> StudioSupport.page("0", "0", null, null, SORTS, "createdAt", true, null),
                "size must be between 1 and 100");
        assertValidation(
                () -> StudioSupport.page("0", "101", null, null, SORTS, "createdAt", true, null),
                "size must be between 1 and 100");
        assertValidation(
                () -> StudioSupport.page("0", "30", "x".repeat(241), null, SORTS, "createdAt", true, null),
                "search is too long");
        assertValidation(
                () -> StudioSupport.page("0", "30", null, "name,sideways", SORTS, "createdAt", true, null),
                "Invalid sort direction");
        assertValidation(
                () -> StudioSupport.page("0", "30", null, "name,asc,extra", SORTS, "createdAt", true, null),
                "Invalid sort");
        assertValidation(
                () -> StudioSupport.page("0", "30", null, "unknown", SORTS, "createdAt", true, null),
                "Unsupported sort field");
        assertValidation(
                () -> StudioSupport.pageRequest("0", "30", "unknown", SORTS, "createdAt", true, null),
                "Unsupported sort field");
        assertValidation(
                () -> StudioSupport.pageRequest("0", "0", null, SORTS, "createdAt", true, null),
                "size must be between 1 and 100");
        assertValidation(
                () -> StudioSupport.pageRequest("0", "101", null, SORTS, "createdAt", true, null),
                "size must be between 1 and 100");
        assertThat(StudioSupport.search("  brot  ")).isEqualTo("brot");
        assertThat(StudioSupport.search(null)).isEmpty();
        assertThat(StudioSupport.search("x".repeat(240))).hasSize(240);
        assertValidation(() -> StudioSupport.search("x".repeat(241)), "search is too long");
    }

    @Test
    void pagingAndLikePatternAreExact() {
        var spec = new StudioSupport.PageSpec(2, 10, "", "createdAt DESC");
        var page = StudioSupport.paged(java.util.List.of("a", "b", "c", "d", "e"), spec, 25);

        assertThat(page.getContent()).containsExactly("a", "b", "c", "d", "e");
        assertThat(page.getMetadata().number()).isEqualTo(2);
        assertThat(page.getMetadata().size()).isEqualTo(10);
        assertThat(page.getMetadata().totalElements()).isEqualTo(25);
        assertThat(StudioSupport.likePattern("100%_a\\b")).isEqualTo("%100\\%\\_a\\\\b%");
    }

    @Test
    void parsersHandleRequiredOptionalAndInvalidValues() {
        var timestamp = OffsetDateTime.of(2026, 1, 2, 3, 4, 5, 0, ZoneOffset.UTC);
        assertThat(StudioSupport.parseTimestamp(" 2026-01-02T03:04:05Z ", "startsAt"))
                .isEqualTo(timestamp);
        assertThat(StudioSupport.parseOptionalTimestamp(null, "startsAt")).isNull();
        assertThat(StudioSupport.parseOptionalTimestamp("2026-01-02T03:04:05Z", "startsAt"))
                .isEqualTo(timestamp);
        assertThat(StudioSupport.parseDate(" 2026-01-02 ", "day")).isEqualTo(LocalDate.of(2026, 1, 2));
        assertThat(StudioSupport.parseOptionalDate(null, "day")).isNull();
        assertThat(StudioSupport.parseOptionalDate("2026-01-02", "day")).isEqualTo(LocalDate.of(2026, 1, 2));
        var uuid = UUID.fromString("11111111-1111-4111-8111-111111111111");
        assertThat(StudioSupport.parseUuid(" " + uuid + " ", "id")).isEqualTo(uuid);
        assertThat(StudioSupport.parseOptionalUuid(null, "id")).isNull();
        assertThat(StudioSupport.parseOptionalUuid(uuid.toString(), "id")).isEqualTo(uuid);
        assertThat(StudioSupport.parseDecimal(" 12.50 ", "amount")).isEqualByComparingTo(new BigDecimal("12.50"));

        assertValidation(() -> StudioSupport.parseTimestamp(null, "startsAt"), "startsAt is required");
        assertValidation(() -> StudioSupport.parseTimestamp("soon", "startsAt"), "Invalid startsAt");
        assertValidation(() -> StudioSupport.parseDate(" ", "day"), "day is required");
        assertValidation(() -> StudioSupport.parseDate("soon", "day"), "Invalid day");
        assertValidation(() -> StudioSupport.parseUuid(null, "id"), "id is required");
        assertValidation(() -> StudioSupport.parseUuid("not-a-uuid", "id"), "Invalid id");
        assertValidation(() -> StudioSupport.parseDecimal("nope", "amount"), "Invalid amount");
    }

    @Test
    void rangesPublicationAndLinksValidate() {
        var start = OffsetDateTime.of(2026, 1, 1, 10, 0, 0, 0, ZoneOffset.UTC);
        var end = start.plusHours(1);
        StudioSupport.requireTimestampRange(start, end);
        StudioSupport.requireOptionalTimestampRange(null, end);
        StudioSupport.requireOptionalTimestampRange(start, null);
        StudioSupport.requireDateRange(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 1));
        StudioSupport.requirePublication(false, null);
        StudioSupport.requirePublication(true, LocalDate.of(2026, 1, 1));
        StudioSupport.requireValidLink("/products");
        StudioSupport.requireValidLink("https://example.test");
        StudioSupport.requireValidLink("mailto:a@example.test");
        StudioSupport.requireValidLink("#section");

        assertValidation(() -> StudioSupport.requireTimestampRange(end, start), "Start must precede end");
        assertValidation(() -> StudioSupport.requireTimestampRange(start, start), "Start must precede end");
        assertValidation(() -> StudioSupport.requireOptionalTimestampRange(end, start), "Start must precede end");
        assertValidation(
                () -> StudioSupport.requireDateRange(LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 1)),
                "End must not be before start");
        assertValidation(() -> StudioSupport.requirePublication(true, null), "A publication date is required");
        assertValidation(
                () -> StudioSupport.requireValidLink("javascript:alert(1)"),
                "Use a relative path, HTTP(S) URL, or email link");
        assertThat(StudioSupport.validLink(null)).isFalse();
        assertThat(StudioSupport.validLink("   ")).isFalse();
        assertThat(StudioSupport.validLink("//evil.example")).isFalse();
        assertThat(StudioSupport.validLink("a\nb")).isFalse();
        assertThat(StudioSupport.validLink("a\\b")).isFalse();
        assertThat(StudioSupport.validLink("/a b")).isFalse();
        assertThat(StudioSupport.validLink("/a\\b")).isFalse();
        assertThat(StudioSupport.validLink("http://[bad")).isFalse();
        assertThat(StudioSupport.validLink("http://?x")).isFalse();
        assertThat(StudioSupport.validLink("http://#f")).isFalse();
        assertThat(StudioSupport.validLink("http:foo")).isTrue();
        assertThat(StudioSupport.validLink("https://example.test/a?b=1")).isTrue();
    }

    @Test
    void formattingTimestampAndIdentityHelpersAreStable() {
        var instant = OffsetDateTime.of(2026, 2, 3, 4, 5, 6, 0, ZoneOffset.UTC);
        var uuid = UUID.fromString("11111111-1111-4111-8111-111111111111");
        assertThat(StudioSupport.sameInstant(instant, instant.withOffsetSameInstant(ZoneOffset.ofHours(2))))
                .isTrue();
        assertThat(StudioSupport.sameInstant(instant, null)).isFalse();
        assertThat(StudioSupport.sameInstant(null, instant)).isFalse();
        assertThat(StudioSupport.trim("  x ")).isEqualTo("x");
        assertThat(StudioSupport.trim(null)).isNull();
        assertThat(StudioSupport.timestamp(instant)).isEqualTo(instant.toString());
        assertThat(StudioSupport.timestamp(OffsetDateTime.of(2026, 2, 3, 4, 5, 0, 0, ZoneOffset.UTC)))
                .isEqualTo("2026-02-03T04:05:00Z");
        assertThat(StudioSupport.timestamp(OffsetDateTime.of(2026, 2, 3, 4, 5, 0, 0, ZoneOffset.ofHours(2))))
                .isEqualTo("2026-02-03T04:05:00+02:00");
        assertThat(StudioSupport.timestamp(null)).isNull();
        assertThat(StudioSupport.date(LocalDate.of(2026, 2, 3))).isEqualTo("2026-02-03");
        assertThat(StudioSupport.date(null)).isNull();
        assertThat(StudioSupport.uuid(uuid)).isEqualTo(uuid.toString());
        assertThat(StudioSupport.uuid(null)).isNull();
        var future = StudioSupport.now().plusSeconds(60);
        assertThat(StudioSupport.nextTimestamp(null)).isNotNull();
        assertThat(StudioSupport.nextTimestamp(future)).isEqualTo(future.plusNanos(1000));
    }

    @Test
    void integrityAndErrorFactoriesUseStableCodes() {
        assertThatThrownBy(() -> StudioSupport.translateIntegrity(integrity("23505")))
                .isInstanceOf(ApiException.class)
                .extracting(error -> ((ApiException) error).code())
                .isEqualTo("resource.conflict");
        assertThatThrownBy(() -> StudioSupport.translateIntegrity(integrity("23503")))
                .isInstanceOf(ApiException.class)
                .extracting(error -> ((ApiException) error).code())
                .isEqualTo("resource.not_found");
        assertValidation(() -> StudioSupport.translateIntegrity(integrity("23514")), "Request failed validation");
        assertValidation(() -> StudioSupport.translateIntegrity(integrity("23502")), "Request failed validation");
        assertThatThrownBy(() -> StudioSupport.translateIntegrity(integrity("99999")))
                .isInstanceOf(ApiException.class)
                .extracting(error -> ((ApiException) error).code())
                .isEqualTo("resource.conflict");
        assertThatThrownBy(() -> StudioSupport.translateIntegrity(new DataIntegrityViolationException("no cause")))
                .isInstanceOf(ApiException.class)
                .extracting(error -> ((ApiException) error).code())
                .isEqualTo("resource.conflict");

        assertThat(StudioSupport.validation("bad").code()).isEqualTo("validation.failed");
        assertThat(StudioSupport.notFound("missing").code()).isEqualTo("resource.not_found");
        assertThat(StudioSupport.conflict().code()).isEqualTo("resource.conflict");
        assertThat(StudioSupport.forbidden("no").code()).isEqualTo("auth.forbidden");
    }

    private static DataIntegrityViolationException integrity(String state) {
        return new DataIntegrityViolationException("integrity", new SQLException("db", state));
    }

    private static void assertValidation(Runnable run, String message) {
        assertThatThrownBy(run::run).isInstanceOf(ApiException.class).satisfies(error -> {
            var api = (ApiException) error;
            assertThat(api.code()).isEqualTo("validation.failed");
            assertThat(api.getMessage()).isEqualTo(message);
        });
    }
}
