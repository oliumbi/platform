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
                environment("PLATFORM_DATABASE_USER", "platform"),
                environment("PLATFORM_DATABASE_PASSWORD", ""));
    }

    static MigrateResult migrate(String url, String user, String password) {
        var result = Flyway.configure()
                .dataSource(url, user, password)
                .locations("classpath:db/migration")
                .load()
                .migrate();
        log.info(
                "Database migration completed: {} migrations executed, schema now at {}",
                result.migrationsExecuted,
                result.targetSchemaVersion);
        return result;
    }

    private static String environment(String name, String fallback) {
        var value = System.getenv(name);
        return value == null ? fallback : value;
    }
}
