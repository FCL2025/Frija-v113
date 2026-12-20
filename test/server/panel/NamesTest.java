package server.panel;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The matching and ordering of Names.find; the name tables need WZ data. */
class NamesTest {

    private static final Map<Integer, String> NAMES = new LinkedHashMap<>();

    static {
        NAMES.put(1000, "Big Blue Snail");
        NAMES.put(100, "Blue Snail Shell");
        NAMES.put(2100, "blue snail");
        NAMES.put(1001, null);
    }

    private static List<Integer> ids(final String q) {
        return Names.find(NAMES, q).stream().map(Map.Entry::getKey).toList();
    }

    @Test
    @DisplayName("a name matches anywhere, exact first, then prefix, then the rest")
    void byName() {
        assertEquals(List.of(2100, 100, 1000), ids(" Blue SNAIL "));
        assertEquals(List.of(), ids("mushroom"));
        assertEquals(List.of(), ids("  "));
    }

    @Test
    @DisplayName("a number matches the start of the id, exact first")
    void byId() {
        assertEquals(List.of(100, 1000, 1001), ids("100"));
        assertEquals(List.of(), ids("99999999999999"), "longer than an int");
    }

    @Test
    @DisplayName("the panel search stops at the limit")
    void limit() {
        assertEquals(2, Names.search(NAMES, "snail", 2).size());
    }
}
