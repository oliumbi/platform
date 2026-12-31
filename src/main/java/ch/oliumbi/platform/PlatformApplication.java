package ch.oliumbi.platform;

import java.util.Arrays;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class PlatformApplication {

    private static final Logger log = LoggerFactory.getLogger(PlatformApplication.class);
    static final String MIGRATE_ARGUMENT = "--migrate";
    static final String CONNECT_RETRIES_ENV = "PLATFORM_MIGRATION_CONNECT_RETRIES";
    static final String CONNECT_RETRIES_INTERVAL_ENV = "PLATFORM_MIGRATION_CONNECT_RETRIES_INTERVAL";
    static final int DEFAULT_CONNECT_RETRIES = 60;
    static final int DEFAULT_CONNECT_RETRIES_INTERVAL_SECONDS = 2;

    public static void main(String[] args) {
        if (Arrays.asList(args).contains(MIGRATE_ARGUMENT)) {
            migrate();
            return;
        }
        SpringApplication.run(PlatformApplication.class, args);
    }

    static MigrateResult migrate() {
        return migrate(
                "jdbc:" + environment("DATABASE_URL", "postgresql://localhost:5432/apps"),
                environment("PLATFORM_MIGRATION_DATABASE_USER", "platform_migrator"),
                environment("PLATFORM_MIGRATION_DATABASE_PASSWORD", ""),
                environmentInt(CONNECT_RETRIES_ENV, DEFAULT_CONNECT_RETRIES),
                environmentInt(CONNECT_RETRIES_INTERVAL_ENV, DEFAULT_CONNECT_RETRIES_INTERVAL_SECONDS));
    }

    static MigrateResult migrate(String url, String user, String password) {
        return migrate(url, user, password, DEFAULT_CONNECT_RETRIES, DEFAULT_CONNECT_RETRIES_INTERVAL_SECONDS);
    }

    static MigrateResult migrate(
            String url, String user, String password, int connectRetries, int connectRetriesInterval) {
        // The one-shot migrator starts with PostgreSQL on boot; Flyway retries
        // the initial connection instead of racing the database readiness.
        var flyway = Flyway.configure()
                .dataSource(url, user, password)
                .locations("classpath:db/migration")
                .connectRetries(connectRetries)
                .connectRetriesInterval(connectRetriesInterval)
                .load();
        var result = flyway.migrate();
        var current = flyway.info().current();
        var version = result.targetSchemaVersion != null
                ? result.targetSchemaVersion
                : current == null || current.getVersion() == null
                        ? "unknown"
                        : current.getVersion().getVersion();
        if (result.migrationsExecuted == 0) {
            log.info("Database migration completed: no migrations executed, schema already at {}", version);
        } else {
            log.info(
                    "Database migration completed: {} migrations executed, schema now at {}",
                    result.migrationsExecuted,
                    version);
        }
        return result;
    }

    private static String environment(String name, String fallback) {
        var value = System.getenv(name);
        return value == null ? fallback : value;
    }

    private static int environmentInt(String name, int fallback) {
        var value = System.getenv(name);
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            var parsed = Integer.parseInt(value.trim());
            return parsed >= 0 ? parsed : fallback;
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }
}
