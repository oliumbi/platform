package ch.oliumbi.platform;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class PlatformMigrationTest {

    @Test
    void oneShotMigrationAppliesThenIsIdempotent() {
        var url = System.getenv("PLATFORM_TEST_JDBC_URL");
        var user = System.getenv("PLATFORM_TEST_DATABASE_USER");
        var password = System.getenv("PLATFORM_TEST_DATABASE_PASSWORD");

        // Seeding the first call makes this deterministic whether the shared
        // test database is brand new or already migrated by another suite.
        var first = PlatformApplication.migrate(url, user, password);
        var second = PlatformApplication.migrate(url, user, password);

        assertThat(first.success).isTrue();
        assertThat(second.success).isTrue();
        assertThat(second.migrationsExecuted).isZero();
    }
}
