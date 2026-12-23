package scripting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ScriptCacheTest {

    @TempDir
    Path dir;

    private String save(final String content) throws IOException {
        final Path file = dir.resolve("a.js");
        Files.writeString(file, content);
        return file.toString();
    }

    private static Object call(final String path) throws Exception {
        return ScriptCache.load(path).invokeFunction("f");
    }

    @Test
    @DisplayName("a saved file is used at once, an unchanged one is compiled once")
    void edit() throws Exception {
        final String path = save("function f() { return 'a'; }");
        assertEquals("a", call(path));
        assertSame(ScriptCache.compiled(path), ScriptCache.compiled(path));
        final ScriptScope old = ScriptCache.load(path);
        assertTrue(ScriptCache.isCurrent(path, old));

        // The same size, so only the time tells
        Thread.sleep(20);
        save("function f() { return 'b'; }");
        assertEquals("b", call(path));
        assertFalse(ScriptCache.isCurrent(path, old));
        assertEquals("a", old.invokeFunction("f"));
    }

    @Test
    @DisplayName("a script can be added, removed and repaired")
    void missing() throws Exception {
        final String path = dir.resolve("a.js").toString();
        assertNull(ScriptCache.load(path));
        save("function f() { return 1; }");
        assertNotNull(ScriptCache.load(path));
        Files.delete(Path.of(path));
        assertNull(ScriptCache.load(path));
        assertNull(ScriptCache.stamp("no/such\u0000file.js"));
    }
}
