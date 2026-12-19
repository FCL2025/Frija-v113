package server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The bookkeeping behind {@code !setrate}, on plain arrays instead of channels.
 */
class TimedOverrideTest {

    private final int[] first = {1};
    private final int[] second = {5};
    private final TimedOverride<int[]> override = new TimedOverride<>(a -> a[0], (a, v) -> a[0] = v);

    @Test
    @DisplayName("every target gets its own value back")
    void restores() {
        final int round = override.begin(List.of(first, second), 10);
        assertEquals(10, first[0]);
        assertEquals(10, second[0]);
        assertTrue(override.end(round));
        assertEquals(1, first[0]);
        assertEquals(5, second[0]);
    }

    @Test
    @DisplayName("a second round replaces the first and still restores the original")
    void overlapping() {
        final int one = override.begin(List.of(first), 10);
        final int two = override.begin(List.of(first), 20);
        assertFalse(override.end(one));
        assertEquals(20, first[0]);
        assertTrue(override.end(two));
        assertEquals(1, first[0]);
    }

    @Test
    @DisplayName("a value changed by someone else in the meantime is kept")
    void changedMeanwhile() {
        int round = override.begin(List.of(first), 10);
        first[0] = 3;
        assertTrue(override.end(round));
        assertEquals(3, first[0]);

        override.begin(List.of(first), 10);
        first[0] = 4;
        round = override.begin(List.of(first), 20);
        assertTrue(override.end(round));
        assertEquals(4, first[0]);
    }
}
