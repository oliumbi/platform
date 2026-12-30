package ch.oliumbi.platform;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Spring Modulith verifies Java type imports only. Raw SQL can still reach
 * another module's schema, so this fitness function allows cross-schema SQL
 * only in the declared read-model/retention/notification files below.
 */
class ModuleTableOwnershipTest {

    private static final Path SOURCE_ROOT = Path.of("src/main/java/ch/oliumbi/platform");
    private static final Pattern TEXT_BLOCK = Pattern.compile("\"\"\"(.*?)\"\"\"", Pattern.DOTALL);
    private static final Pattern STRING_LITERAL = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Pattern SQL_KEYWORD =
            Pattern.compile("\\b(SELECT|INSERT|UPDATE|DELETE|FROM|JOIN|INTO)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern SCHEMA_TABLE = Pattern.compile(
            "\\b(identity|assets|messaging|queue|studio|analytics|jublawoma|unclet|zelglihof|oliumbi)\\.[a-z_]+");

    private static final Map<String, Set<String>> MODULE_SCHEMAS = Map.of(
            "identity", Set.of("identity"),
            "assets", Set.of("assets"),
            "messaging", Set.of("messaging", "queue"),
            "notifications", Set.of("notifications"),
            "analytics", Set.of("analytics"),
            "studio", Set.of("studio"),
            "jublawoma", Set.of("jublawoma"),
            "unclet", Set.of("unclet"),
            "zelglihof", Set.of("zelglihof"),
            "maintenance", Set.of());

    private static final Set<String> CROSS_MODULE_SQL_ALLOWLIST = Set.of(
            "assets/data/DocumentSlotRepository.java",
            "assets/service/AssetUsageService.java",
            "maintenance/retention/RetentionCleanupRepository.java",
            "notifications/api/NotificationsService.java",
            "notifications/data/AccountNotificationRepository.java",
            "zelglihof/newsletter/campaign/CampaignRepository.java");

    @Test
    void crossSchemaSqlOnlyLivesInDeclaredReadModels() throws IOException {
        List<String> violations = new ArrayList<>();
        try (Stream<Path> files = Files.walk(SOURCE_ROOT)) {
            for (var file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                var relative = SOURCE_ROOT.relativize(file).toString().replace('\\', '/');
                var module = relative.contains("/") ? relative.substring(0, relative.indexOf('/')) : "";
                var ownedSchemas = MODULE_SCHEMAS.getOrDefault(module, Set.of());
                var source = Files.readString(file);
                var sql = new StringBuilder();
                var blockMatcher = TEXT_BLOCK.matcher(source);
                while (blockMatcher.find()) {
                    sql.append(blockMatcher.group(1)).append('\n');
                }
                var withoutBlocks = TEXT_BLOCK.matcher(source).replaceAll(" ");
                var stringMatcher = STRING_LITERAL.matcher(withoutBlocks);
                while (stringMatcher.find()) {
                    sql.append(stringMatcher.group(1)).append('\n');
                }
                for (var literal : sql.toString().split("\n")) {
                    if (!SQL_KEYWORD.matcher(literal).find()) {
                        continue;
                    }
                    var tableMatcher = SCHEMA_TABLE.matcher(literal);
                    while (tableMatcher.find()) {
                        var reference = tableMatcher.group();
                        var schema = reference.substring(0, reference.indexOf('.'));
                        if (!ownedSchemas.contains(schema) && !CROSS_MODULE_SQL_ALLOWLIST.contains(relative)) {
                            violations.add(relative + ": " + reference);
                        }
                    }
                }
            }
        }
        assertThat(violations)
                .as("cross-schema SQL must be declared in CROSS_MODULE_SQL_ALLOWLIST")
                .isEmpty();
    }
}
