package ch.oliumbi.platform.zelglihof.publicread;

import ch.oliumbi.platform.shared.web.ApiException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import org.springframework.http.HttpStatus;

public final class ZelglihofTimes {

    private ZelglihofTimes() {
    }

    public static Instant instant(ResultSet resultSet, String column) throws SQLException {
        var value = resultSet.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    public static OffsetDateTime offset(Instant instant) {
        return instant == null ? null : OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    public static Instant parseInstant(String value, String field) {
        if (value == null || value.isBlank()) {
            throw validation(field + " is required");
        }
        try {
            return OffsetDateTime.parse(value.trim()).toInstant();
        } catch (DateTimeParseException offsetException) {
            try {
                return Instant.parse(value.trim());
            } catch (DateTimeParseException instantException) {
                throw validation(field + " must be an ISO-8601 timestamp");
            }
        }
    }

    private static ApiException validation(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", message);
    }
}
