package server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import server.MakerRecipe.Custom;
import server.MakerRecipe.Material;
import server.MakerRecipe.Reward;

class MakerRecipeTest {

    private static MakerRecipe recipe(final int item, final int jobs, final int meso, final Reward... rewards) {
        return new MakerRecipe(item, jobs, 45, 1, meso, 1, 3, 4130000, 0, 0, List.of(),
                List.of(new Material(4000155, 10)), List.of(rewards));
    }

    @Test
    @DisplayName("each class has its bit, 0 is everyone and a GM can make everything")
    void jobs() {
        final MakerRecipe thief = recipe(1, 8, 0);
        assertTrue(thief.allows(400));
        assertTrue(thief.allows(1411));
        assertFalse(thief.allows(112));
        assertFalse(thief.allows(0));
        assertTrue(thief.allows(900));
        final MakerRecipe all = recipe(1, 0, 0);
        assertTrue(all.allows(0));
        assertTrue(all.allows(2112));
        // Several classes, which the WZ can't express
        final MakerRecipe two = recipe(1, 1 | 16, 0);
        assertTrue(two.allows(2112));
        assertTrue(two.allows(520));
        assertFalse(two.allows(212));
    }

    @Test
    @DisplayName("the fee is what the window of the client shows")
    void fee() {
        assertEquals(110_000, recipe(1, 0, 100_000).fee(false, List.of()));
        assertEquals(160_000, recipe(1, 0, 100_000).fee(true, List.of()));
        // Gems of the three grades: 3 * (1 + 2 + 3) tenths more
        assertEquals(340_000, recipe(1, 0, 100_000).fee(true, List.of(4250000, 4250101, 4250202)));
        // Rounded down to a thousand
        assertEquals(1_000, recipe(1, 0, 1_500).fee(false, List.of()));
        assertEquals(0, recipe(1, 0, 0).fee(true, List.of(4250002)));
        final List<Integer> best = List.of(4250002, 4250102, 4250202, 4250302);
        assertEquals(1_560_000_000, recipe(1, 0, MakerRecipe.MAX_MESO).fee(true, best));
    }

    @Test
    @DisplayName("changes replace the recipe, add one or take it away")
    void merge() {
        final Map<Integer, MakerRecipe> wz = Map.of(1, recipe(1, 1, 10), 2, recipe(2, 1, 20), 3, recipe(3, 1, 30));
        final Map<Integer, MakerRecipe> merged = MakerRecipe.merge(wz, Map.of(
                2, new Custom(true, recipe(2, 0, 99)),
                3, new Custom(false, recipe(3, 1, 30)),
                4, new Custom(true, recipe(4, 0, 40))));
        assertEquals(java.util.Set.of(1, 2, 4), merged.keySet());
        assertEquals(10, merged.get(1).meso());
        assertEquals(99, merged.get(2).meso());
    }

    @Test
    @DisplayName("rewards are drawn by weight")
    void rewards() {
        final MakerRecipe gem = recipe(4250001, 0, 0, new Reward(4250000, 9, 2), new Reward(4250001, 1, 7), new Reward(4250002, 1, 1));
        assertEquals(10, gem.totalWeight());
        assertEquals(new Reward(4250000, 9, 2), gem.reward(1));
        assertEquals(4250001, gem.reward(2).itemId());
        assertEquals(4250001, gem.reward(8).itemId());
        assertEquals(4250002, gem.reward(9).itemId());
    }

    @Test
    @DisplayName("quest state 3 is in progress or completed")
    void quests() {
        assertTrue(MakerRecipe.questMatches(3, 1));
        assertTrue(MakerRecipe.questMatches(3, 2));
        assertFalse(MakerRecipe.questMatches(3, 0));
        assertFalse(MakerRecipe.questMatches(2, 1));
    }

    @Test
    @DisplayName("the columns can be read again, and a damaged one is noticed")
    void columns() {
        final List<Material> materials = List.of(new Material(4000155, 10), new Material(4000278, 5));
        assertEquals("4000155:10,4000278:5", MakerRecipe.formatMaterials(materials));
        assertEquals(materials, MakerRecipe.parseMaterials("4000155:10,4000278:5"));
        final List<Reward> rewards = List.of(new Reward(4250000, 9, 2));
        assertEquals(rewards, MakerRecipe.parseRewards(MakerRecipe.formatRewards(rewards)));
        assertEquals(List.of(), MakerRecipe.parseMaterials(""));
        assertThrows(IllegalArgumentException.class, () -> MakerRecipe.parseMaterials("4000155"));
        assertThrows(IllegalArgumentException.class, () -> MakerRecipe.parseMaterials("4000155:0"));
        assertThrows(IllegalArgumentException.class, () -> MakerRecipe.parseRewards("4000155:x:1"));
    }
}
