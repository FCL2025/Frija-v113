package scripting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.Encodings;

class ScriptEncodingCheckTest {

    private static final String TEXT = "cm.sendOk(\"楓之谷\");";

    @Test
    void findsEveryScriptThatIsNotBig5(@TempDir final Path root) throws IOException {
        final Path npc = Files.createDirectories(root.resolve("npc"));
        final Path portal = Files.createDirectories(root.resolve("portal"));
        for (int i = 0; i < 50; i++) {
            Files.write(npc.resolve(i + ".js"), TEXT.getBytes(Encodings.BIG5));
        }
        final Path badPortal = Files.write(portal.resolve("bad.js"), TEXT.getBytes(StandardCharsets.UTF_8));
        final Path badNpc = Files.write(npc.resolve("bad.JS"), TEXT.getBytes(StandardCharsets.UTF_8));
        Files.write(npc.resolve("notes.txt"), TEXT.getBytes(StandardCharsets.UTF_8));

        final ScriptEncodingCheck.Result result = ScriptEncodingCheck.scanEncoding(root);

        assertEquals(52, result.total());
        assertEquals(List.of(slashes(badNpc), slashes(badPortal)), result.bad());
        assertFalse(result.compileChecked());
    }

    @Test
    void missingDirectoryIsAnEmptyResult(@TempDir final Path root) {
        final ScriptEncodingCheck.Result result = ScriptEncodingCheck.scanEncoding(root.resolve("none"));
        assertEquals(0, result.total());
        assertTrue(result.ok());
    }

    private static String slashes(final Path p) {
        return p.toString().replace('\\', '/');
    }
}
