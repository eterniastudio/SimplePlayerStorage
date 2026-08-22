package net.axther.simpleplayerstorage.resources;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class TranslationValidationTest {
    private static final Pattern LITERAL_TRANSLATION =
            Pattern.compile("translatable\\(\\s*\\\"([^\\\"]+)\\\"\\s*[,)]");

    @Test
    void everyLiteralComponentTranslationExistsInEnglish() throws Exception {
        JsonObject translations = JsonParser.parseString(Files.readString(Path.of(
                "src", "main", "resources", "assets", "simpleplayerstorage", "lang", "en_us.json")))
                .getAsJsonObject();
        for (String root : new String[] {"main", "client"}) {
            Path sourceRoot = Path.of("src", root, "java");
            try (var sources = Files.walk(sourceRoot)) {
                for (Path source : sources.filter(path -> path.toString().endsWith(".java")).toList()) {
                    var matcher = LITERAL_TRANSLATION.matcher(Files.readString(source));
                    while (matcher.find()) {
                        assertTrue(translations.has(matcher.group(1)),
                                () -> source + " references missing translation " + matcher.group(1));
                    }
                }
            }
        }
    }
}
