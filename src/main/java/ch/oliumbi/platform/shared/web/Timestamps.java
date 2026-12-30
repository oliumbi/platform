package ch.oliumbi.platform.shared.web;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Stable ISO-8601 response timestamps. {@link OffsetDateTime#toString()} and
 * friends use the shortest representation, omitting zero seconds/fractions,
 * which breaks web validators and differs from legacy JavaScript
 * {@code toISOString()} output. Always emit seconds (fraction only if present).
 */
public final class Timestamps {

    private Timestamps() {}

    public static String iso(OffsetDateTime value) {
        return value == null ? null : DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(value);
    }

    public static String iso(Instant value) {
        return value == null ? null : DateTimeFormatter.ISO_INSTANT.format(value);
    }
}
