package ch.oliumbi.platform.shared.studio;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Public read decisions ask the database clock instead of the JVM clock so
 * publication and promotion boundaries match the write path and legacy SQL
 * {@code current_date}/{@code now()}.
 */
@Component
public class DatabaseClock {

    private final JdbcTemplate jdbc;

    public DatabaseClock(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public LocalDate currentDate() {
        return jdbc.queryForObject("select current_date", LocalDate.class);
    }

    public OffsetDateTime now() {
        return jdbc.queryForObject("select now()", OffsetDateTime.class);
    }
}
