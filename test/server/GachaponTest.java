package server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import server.Gachapon.Machine;
import server.Gachapon.Prize;

class GachaponTest {

    private static final Prize RARE = new Prize(1, 1, 10_000, true);
    private static final Prize UNCOMMON = new Prize(2, 1, 190_000, false);
    private static final Prize A = new Prize(3, 1, null, false);
    private static final Prize B = new Prize(4, 1, null, false);
    private static final Prize C = new Prize(5, 1, null, false);
    private static final Prize D = new Prize(6, 1, null, false);

    private static Machine machine(final Prize... prizes) {
        return new Machine(9100100, "", 5220000, 1, 0, 0, true, List.of(prizes));
    }

    @Test
    @DisplayName("prizes without a chance share what the others leave")
    void percent() {
        final Machine machine = machine(A, RARE, B, UNCOMMON, C, D);
        assertEquals(1, machine.percent(RARE), 1e-9);
        assertEquals(19, machine.percent(UNCOMMON), 1e-9);
        assertEquals(20, machine.percent(A), 1e-9);
        assertSame(RARE, machine.byChance()[0]);
    }

    @Test
    @DisplayName("every number leads to the prize it belongs to")
    void draw() {
        final List<Prize> prizes = List.of(A, RARE, B, UNCOMMON, C, D);
        final Map<Prize, Integer> won = new HashMap<>();
        for (int i = 0; i < Gachapon.TOTAL; i++) {
            final int roll = i;
            // The second number picks one of those that share the rest
            won.merge(Gachapon.draw(prizes, bound -> bound == Gachapon.TOTAL ? roll : roll % bound), 1, Integer::sum);
        }
        assertEquals(Map.of(RARE, 10_000, UNCOMMON, 190_000, A, 200_000, B, 200_000, C, 200_000, D, 200_000), won);
    }

    @Test
    @DisplayName("without prizes that share, a missing item leaves the others in proportion")
    void incomplete() {
        final Machine machine = machine(new Prize(1, 1, 250_000, false), new Prize(2, 1, 250_000, false));
        assertEquals(50, machine.percent(machine.prizes().getFirst()), 1e-9);
        assertSame(machine.prizes().get(1), Gachapon.draw(machine.prizes(), bound -> bound - 1));
    }

    @Test
    @DisplayName("an empty machine has nothing to win")
    void empty() {
        assertNull(Gachapon.draw(List.of(), bound -> 0));
    }

    @Test
    @DisplayName("the script of the machines is where the server looks for it")
    void script() {
        assertTrue(Files.isRegularFile(Path.of("Libs/scripts", Gachapon.SCRIPT + ".js")));
    }
}
