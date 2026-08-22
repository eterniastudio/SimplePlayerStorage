package net.axther.simpleplayerstorage.resources;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class ResourceJsonValidationTest {
    @Test
    void everyShippedJsonResourceParses() throws Exception {
        try (var files = Files.walk(Path.of("src", "main", "resources"))) {
            for (Path path : files.filter(file -> file.toString().endsWith(".json")).toList()) {
                assertDoesNotThrow(() -> JsonParser.parseString(Files.readString(path)), path.toString());
            }
        }
    }
}
