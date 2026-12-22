package ch.oliumbi.platform;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class PlatformMigrationTest {

    @Test
    void oneShotMigrationIsIdempotentAgainstMigratedDatabase() {
        var result = PlatformApplication.migrate(
                System.getenv("PLATFORM_TEST_JDBC_URL"),
                System.getenv("PLATFORM_TEST_DATABASE_USER"),
                System.getenv("PLATFORM_TEST_DATABASE_PASSWORD"));

        assertThat(result.success).isTrue();
        assertThat(result.migrationsExecuted).isZero();
    }
}
