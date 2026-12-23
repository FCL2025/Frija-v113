package server;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What one item costs with the Maker skill (強化合成), either from
 * {@code Etc.wz/ItemMake.img} or from the panel. Only the data and its rules,
 * so that it can be tested; {@link MakerRecipes} holds the recipes in use.
 *
 * @param jobs a bit for each class: 1 warrior, 2 magician, 4 bowman, 8 thief, 16 pirate. 0 = everyone.
 *             The same numbers name the folders of {@code ItemMake.img}
 * @param tuc how many strengthening gems can be added
 * @param catalyst item that randomizes the stats, 0 = none
 * @param reqItem the player has to carry it to see the recipe, 0 = none
 * @param reqEquip the player has to wear it to see the recipe, 0 = none
 * @param rewards if there are any, the player gets one of them instead of the item
 */
public record MakerRecipe(int itemId, int jobs, int reqLevel, int skillLevel, int meso, int quantity, int tuc,
        int catalyst, int reqItem, int reqEquip, List<Quest> quests, List<Material> materials, List<Reward> rewards) {

    /**
     * The window of the client has exactly this many slots for materials and
     * gems and writes past them without a check.
     */
    public static final int MAX_MATERIALS = 6;
    public static final int MAX_GEMS = 4;
    /** Our own limit, for the size of the packet. */
    public static final int MAX_REWARDS = 20;
    /** The client compares with the one byte level, which stops at 255. */
    public static final int MAX_LEVEL = 255;
    /** Below what {@link #fee} could overflow with a catalyst and four of the best gems. */
    public static final int MAX_MESO = 300_000_000;
    public static final int ALL_JOBS = 1 | 2 | 4 | 8 | 16;

    /** @param state 1 = in progress, 2 = completed, 3 = either */
    public record Quest(int questId, int state) {
    }

    public record Material(int itemId, int count) {
    }

    /** @param weight compared with the sum of all weights */
    public record Reward(int itemId, int count, int weight) {
    }

    public MakerRecipe {
        quests = List.copyOf(quests);
        materials = List.copyOf(materials);
        rewards = List.copyOf(rewards);
    }

    /** What the panel or the database changed. */
    public record Custom(boolean enabled, MakerRecipe recipe) {
    }

    /** The recipes in use: those of the WZ, with the changed ones replaced and the disabled ones left out. */
    public static Map<Integer, MakerRecipe> merge(final Map<Integer, MakerRecipe> wz, final Map<Integer, Custom> custom) {
        final Map<Integer, MakerRecipe> merged = new LinkedHashMap<>(wz);
        custom.forEach((item, change) -> {
            if (change.enabled()) {
                merged.put(item, change.recipe());
            } else {
                merged.remove(item);
            }
        });
        return merged;
    }

    /** The class of a job as the client sees it: 0 = beginner, 1 to 5, 9 = GM, who can make everything. */
    public boolean allows(final int job) {
        final int group = job % 1000 / 100;
        return jobs == 0 || group == 9 || group > 0 && (jobs & 1 << (group - 1)) != 0;
    }

    public static boolean questMatches(final int required, final int actual) {
        return required == 3 ? actual == 1 || actual == 2 : actual == required;
    }

    /**
     * The fee the window shows (0x82C2B2 of the v113 client). Charging anything
     * else would differ from what the player agreed to.
     */
    public int fee(final boolean withCatalyst, final List<Integer> gems) {
        int tenths = withCatalyst ? 6 : 1;
        for (final int gem : gems) {
            tenths += 3 * (gem % 10 + 1);
        }
        final long total = meso + (long) (meso / 10) * tenths;
        return (int) (total - total % 1000);
    }

    /** @param roll from 0 to below the sum of the weights */
    public Reward reward(final int roll) {
        int left = roll;
        for (final Reward reward : rewards) {
            left -= reward.weight();
            if (left < 0) {
                return reward;
            }
        }
        return rewards.getLast();
    }

    public int totalWeight() {
        return rewards.stream().mapToInt(Reward::weight).sum();
    }

    /* The columns `materials` and `rewards` of the table: "4000155:10,4000278:5" */

    public static String formatMaterials(final List<Material> materials) {
        return String.join(",", materials.stream().map(m -> m.itemId() + ":" + m.count()).toList());
    }

    public static String formatRewards(final List<Reward> rewards) {
        return String.join(",", rewards.stream().map(r -> r.itemId() + ":" + r.count() + ":" + r.weight()).toList());
    }

    /** @throws IllegalArgumentException if the text was not written by {@link #formatMaterials} */
    public static List<Material> parseMaterials(final String text) {
        return parse(text, 2).stream().map(n -> new Material(n[0], n[1])).toList();
    }

    /** @throws IllegalArgumentException if the text was not written by {@link #formatRewards} */
    public static List<Reward> parseRewards(final String text) {
        return parse(text, 3).stream().map(n -> new Reward(n[0], n[1], n[2])).toList();
    }

    private static List<int[]> parse(final String text, final int fields) {
        final List<int[]> rows = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return rows;
        }
        for (final String row : text.split(",")) {
            final String[] parts = row.trim().split(":");
            if (parts.length != fields) {
                throw new IllegalArgumentException(row);
            }
            final int[] numbers = new int[fields];
            for (int i = 0; i < fields; i++) {
                numbers[i] = Integer.parseInt(parts[i].trim());
                if (numbers[i] <= 0) {
                    throw new IllegalArgumentException(row);
                }
            }
            rows.add(numbers);
        }
        return rows;
    }
}
