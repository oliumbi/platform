package ch.oliumbi.platform.shared.studio;

import ch.oliumbi.platform.shared.web.ApiException;
import ch.oliumbi.platform.shared.web.Timestamps;
import java.math.BigDecimal;
import java.net.URI;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;

/**
 * Shared parsing, paging and validation helpers for Studio-facing endpoints.
 * Keeping these in one place avoids three drifting copies across site modules.
 */
public final class StudioSupport {

    public static final int DEFAULT_PAGE_SIZE = 30;
    public static final int MAX_PAGE_SIZE = 100;
    public static final int MAX_SEARCH_LENGTH = 240;
    // Same shape as the web's Zod email contract (trim + lowercase first).
    public static final String EMAIL_PATTERN =
            "^(?:[A-Za-z0-9_'\\-]+\\.)*[A-Za-z0-9_'\\-]*[A-Za-z0-9_+\\-]@(?:[A-Za-z0-9][A-Za-z0-9\\-]*\\.)+[A-Za-z]{2,}$";

    private static final Set<String> ALLOWED_LINK_SCHEMES = Set.of("http", "https", "mailto");

    private StudioSupport() {}

    public record PageSpec(int page, int size, String search, String orderBy) {}

    public static PageSpec page(
            String page,
            String size,
            String search,
            String sort,
            Map<String, String> allowedSort,
            String defaultField,
            boolean defaultDescending,
            String tieBreaker) {
        var pageNumber = parseInt(page, 0, "page");
        if (pageNumber < 0) {
            throw validation("page must not be negative");
        }
        var pageSize = parseInt(size, DEFAULT_PAGE_SIZE, "size");
        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw validation("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        var searchValue = search == null ? "" : search.trim();
        if (searchValue.length() > MAX_SEARCH_LENGTH) {
            throw validation("search is too long");
        }

        var field = defaultField;
        var descending = defaultDescending;
        if (sort != null && !sort.isBlank()) {
            var parts = sort.trim().split(",", -1);
            if (parts.length > 2 || parts[0].isBlank()) {
                throw validation("Invalid sort");
            }
            field = parts[0].trim();
            if (parts.length == 2 && !parts[1].isBlank()) {
                var direction = parts[1].trim().toLowerCase(Locale.ROOT);
                if ("asc".equals(direction)) {
                    descending = false;
                } else if ("desc".equals(direction)) {
                    descending = true;
                } else {
                    throw validation("Invalid sort direction");
                }
            }
        }
        var column = allowedSort.get(field);
        if (column == null) {
            throw validation("Unsupported sort field");
        }
        var orderBy = column + (descending ? " DESC" : " ASC");
        if (tieBreaker != null && !tieBreaker.isBlank()) {
            orderBy = orderBy + ", " + tieBreaker;
        }
        return new PageSpec(pageNumber, pageSize, searchValue, orderBy);
    }

    public static <T> PagedModel<T> paged(List<T> items, PageSpec spec, long total) {
        return new PagedModel<>(new PageImpl<>(items, PageRequest.of(spec.page(), spec.size()), total));
    }

    /**
     * Validates paging/sort input for JPA repositories. The sort map maps API
     * field names to JPA property names.
     */
    public static PageRequest pageRequest(
            String page,
            String size,
            String sort,
            Map<String, String> allowedSort,
            String defaultField,
            boolean defaultDescending,
            String tieBreakerProperty) {
        var pageNumber = parseInt(page, 0, "page");
        if (pageNumber < 0) {
            throw validation("page must not be negative");
        }
        var pageSize = parseInt(size, DEFAULT_PAGE_SIZE, "size");
        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw validation("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        var field = defaultField;
        var descending = defaultDescending;
        if (sort != null && !sort.isBlank()) {
            var parts = sort.trim().split(",", -1);
            if (parts.length > 2 || parts[0].isBlank()) {
                throw validation("Invalid sort");
            }
            field = parts[0].trim();
            if (parts.length == 2 && !parts[1].isBlank()) {
                var direction = parts[1].trim().toLowerCase(Locale.ROOT);
                if ("asc".equals(direction)) {
                    descending = false;
                } else if ("desc".equals(direction)) {
                    descending = true;
                } else {
                    throw validation("Invalid sort direction");
                }
            }
        }
        var property = allowedSort.get(field);
        if (property == null) {
            throw validation("Unsupported sort field");
        }
        var orders = new java.util.ArrayList<Sort.Order>();
        orders.add(descending ? Sort.Order.desc(property) : Sort.Order.asc(property));
        if (tieBreakerProperty != null && !tieBreakerProperty.isBlank()) {
            for (var tieBreaker : tieBreakerProperty.split(",")) {
                if (!tieBreaker.isBlank()) {
                    orders.add(Sort.Order.asc(tieBreaker.trim()));
                }
            }
        }
        return PageRequest.of(pageNumber, pageSize, Sort.by(orders));
    }

    public static String search(String search) {
        var value = search == null ? "" : search.trim();
        if (value.length() > MAX_SEARCH_LENGTH) {
            throw validation("search is too long");
        }
        return value;
    }

    public static String likePattern(String search) {
        return "%" + search.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }

    public static OffsetDateTime parseTimestamp(String value, String field) {
        if (value == null || value.isBlank()) {
            throw validation(field + " is required");
        }
        try {
            return OffsetDateTime.parse(value.trim());
        } catch (DateTimeParseException exception) {
            throw validation("Invalid " + field);
        }
    }

    public static OffsetDateTime parseOptionalTimestamp(String value, String field) {
        return value == null ? null : parseTimestamp(value, field);
    }

    public static LocalDate parseDate(String value, String field) {
        if (value == null || value.isBlank()) {
            throw validation(field + " is required");
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException exception) {
            throw validation("Invalid " + field);
        }
    }

    public static LocalDate parseOptionalDate(String value, String field) {
        return value == null ? null : parseDate(value, field);
    }

    public static UUID parseUuid(String value, String field) {
        if (value == null || value.isBlank()) {
            throw validation(field + " is required");
        }
        try {
            return UUID.fromString(value.trim());
        } catch (IllegalArgumentException exception) {
            throw validation("Invalid " + field);
        }
    }

    public static UUID parseOptionalUuid(String value, String field) {
        return value == null ? null : parseUuid(value, field);
    }

    public static BigDecimal parseDecimal(String value, String field) {
        try {
            return new BigDecimal(value.trim());
        } catch (RuntimeException exception) {
            throw validation("Invalid " + field);
        }
    }

    public static void requireTimestampRange(OffsetDateTime start, OffsetDateTime end) {
        if (!start.isBefore(end)) {
            throw validation("Start must precede end");
        }
    }

    public static void requireOptionalTimestampRange(OffsetDateTime start, OffsetDateTime end) {
        if (start != null && end != null && !start.isBefore(end)) {
            throw validation("Start must precede end");
        }
    }

    public static void requireDateRange(LocalDate start, LocalDate end) {
        if (start.isAfter(end)) {
            throw validation("End must not be before start");
        }
    }

    public static void requirePublication(boolean published, LocalDate publishedOn) {
        if (published && publishedOn == null) {
            throw validation("A publication date is required");
        }
    }

    public static void requireValidLink(String link) {
        if (!validLink(link)) {
            throw validation("Use a relative path, HTTP(S) URL, or email link");
        }
    }

    public static boolean validLink(String value) {
        if (value == null) {
            return false;
        }
        var link = value.trim();
        if (link.isEmpty()) {
            return false;
        }
        for (var index = 0; index < link.length(); index++) {
            var character = link.charAt(index);
            if (character <= 32 || character == 127 || character == '\\') {
                return false;
            }
        }
        if (link.startsWith("#")) {
            return true;
        }
        if (link.startsWith("/") && !link.startsWith("//")) {
            return true;
        }
        try {
            var uri = URI.create(link);
            var scheme = uri.getScheme();
            if (scheme == null || !ALLOWED_LINK_SCHEMES.contains(scheme.toLowerCase(Locale.ROOT))) {
                return false;
            }
            if ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)) {
                if (uri.isOpaque()) {
                    return !uri.getRawSchemeSpecificPart().isEmpty();
                }
                var ssp = uri.getRawSchemeSpecificPart();
                // Reject empty authorities such as http://?x or http://#f,
                // which the browser URL parser rejects as well.
                return !(ssp.equals("//") || ssp.startsWith("//?") || ssp.startsWith("//#"));
            }
            return true;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    public static boolean sameInstant(OffsetDateTime left, OffsetDateTime right) {
        return left != null && right != null && left.toInstant().equals(right.toInstant());
    }

    public static OffsetDateTime nextTimestamp(OffsetDateTime previous) {
        var now = now();
        if (previous == null || !now.isAfter(previous)) {
            return (previous == null ? now : previous).plus(1, ChronoUnit.MICROS);
        }
        return now;
    }

    public static String trim(String value) {
        return value == null ? null : value.trim();
    }

    public static String timestamp(OffsetDateTime value) {
        return Timestamps.iso(value);
    }

    public static String date(LocalDate value) {
        return value == null ? null : value.toString();
    }

    public static String uuid(UUID value) {
        return value == null ? null : value.toString();
    }

    public static OffsetDateTime now() {
        return OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
    }

    public static void translateIntegrity(DataIntegrityViolationException exception) {
        var state = sqlState(exception);
        if ("23505".equals(state)) {
            throw new ApiException(
                    HttpStatus.CONFLICT, "resource.conflict", "Record conflicts with an existing record");
        }
        if ("23503".equals(state)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "resource.not_found", "A related record is missing");
        }
        if ("23514".equals(state) || "23502".equals(state)) {
            throw validation("Request failed validation");
        }
        throw new ApiException(HttpStatus.CONFLICT, "resource.conflict", "Record conflicts with existing data");
    }

    public static ApiException validation(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", message);
    }

    public static ApiException notFound(String message) {
        return new ApiException(HttpStatus.NOT_FOUND, "resource.not_found", message);
    }

    public static ApiException conflict() {
        return new ApiException(HttpStatus.CONFLICT, "resource.conflict", "Record changed since it was loaded");
    }

    public static ApiException forbidden(String message) {
        return new ApiException(HttpStatus.FORBIDDEN, "auth.forbidden", message);
    }

    private static int parseInt(String value, int fallback, String field) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException exception) {
            throw validation("Invalid " + field);
        }
    }

    private static String sqlState(Throwable failure) {
        var current = failure;
        while (current != null) {
            if (current instanceof SQLException sql && sql.getSQLState() != null) {
                return sql.getSQLState();
            }
            current = current.getCause();
        }
        return null;
    }
}
