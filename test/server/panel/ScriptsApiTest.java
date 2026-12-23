package server.panel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ScriptsApiTest {

    @Test
    @DisplayName("only own scripts have folders and names in Chinese")
    void names() {
        assertEquals("9010000.js", ScriptsApi.name("npc", null, "9010000.js"));
        assertEquals("02_傳送/傳送.js", ScriptsApi.name("custom", "02_傳送", "傳送.js"));
        assertEquals("test.js", ScriptsApi.name("custom", null, "test.js"));
        assertThrows(Router.HttpError.class, () -> ScriptsApi.name("npc", null, "傳送.js"));
        assertThrows(Router.HttpError.class, () -> ScriptsApi.name("npc", "a", "b.js"));
    }

    @Test
    @DisplayName("nothing leads out of the folder")
    void outside() {
        for (final String folder : new String[] {"..", ".", "a\\b", "C:", " a", "a.", ""}) {
            assertThrows(Router.HttpError.class, () -> ScriptsApi.name("custom", folder, "a.js"), folder);
        }
        for (final String name : new String[] {"..\\a.js", "a/b.js", ".js", "a.txt", "..js", "a\u0000.js"}) {
            assertThrows(Router.HttpError.class, () -> ScriptsApi.name("custom", "x", name), name);
        }
    }
}
