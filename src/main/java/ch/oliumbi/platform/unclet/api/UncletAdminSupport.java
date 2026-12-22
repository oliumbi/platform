package ch.oliumbi.platform.unclet.api;

import ch.oliumbi.platform.shared.web.ApiException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

final class UncletAdminSupport {

    static final int DEFAULT_PAGE_SIZE = 30;
    static final int MAX_PAGE_SIZE = 100;
    static final int MAX_SEARCH_LENGTH = 240;

    private UncletAdminSupport() {
    }

    record PageSpec(int page, int size, String search, String orderBy) {
    }

    static PageSpec page(String page,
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

    static <T> PagedModel<T> paged(List<T> items, PageSpec spec, long total) {
        return new PagedModel<>(new PageImpl<>(items, PageRequest.of(spec.page(), spec.size()), total));
    }

    static String likePattern(String search) {
        return "%" + search
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_") + "%";
    }

    static OffsetDateTime parseTimestamp(String value, String field) {
        if (value == null || value.isBlank()) {
            throw validation(field + " is required");
        }
        try {
            return OffsetDateTime.parse(value.trim());
        } catch (DateTimeParseException exception) {
            throw validation("Invalid " + field);
        }
    }

    static LocalDate parseDate(String value, String field) {
        if (value == null || value.isBlank()) {
            throw validation(field + " is required");
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException exception) {
            throw validation("Invalid " + field);
        }
    }

    static LocalDate parseOptionalDate(String value, String field) {
        return value == null ? null : parseDate(value, field);
    }

    static UUID parseUuid(String value, String field) {
        if (value == null || value.isBlank()) {
            throw validation(field + " is required");
        }
        try {
            return UUID.fromString(value.trim());
        } catch (IllegalArgumentException exception) {
            throw validation("Invalid " + field);
        }
    }

    static UUID parseOptionalUuid(String value, String field) {
        return value == null ? null : parseUuid(value, field);
    }

    static void requirePublication(boolean published, LocalDate publishedOn) {
        if (published && publishedOn == null) {
            throw validation("A publication date is required");
        }
    }

    static String trim(String value) {
        return value == null ? null : value.trim();
    }

    static String timestamp(OffsetDateTime value) {
        return value == null ? null : value.toString();
    }

    static String date(LocalDate value) {
        return value == null ? null : value.toString();
    }

    static OffsetDateTime now() {
        return OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
    }

    static void translateIntegrity(DataIntegrityViolationException exception) {
        var state = sqlState(exception);
        if ("23505".equals(state)) {
            throw new ApiException(HttpStatus.CONFLICT, "resource.conflict",
                    "Record conflicts with an existing record");
        }
        if ("23503".equals(state)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "resource.not_found",
                    "A related record is missing");
        }
        if ("23514".equals(state) || "23502".equals(state)) {
            throw validation("Request failed validation");
        }
        throw new ApiException(HttpStatus.CONFLICT, "resource.conflict",
                "Record conflicts with existing data");
    }

    static ApiException validation(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", message);
    }

    static ApiException notFound(String message) {
        return new ApiException(HttpStatus.NOT_FOUND, "resource.not_found", message);
    }

    static ApiException conflict() {
        return new ApiException(HttpStatus.CONFLICT, "resource.conflict",
                "Record changed since it was loaded");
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
