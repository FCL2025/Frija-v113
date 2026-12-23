package server.panel;

import client.inventory.MapleInventoryType;
import constants.ItemConstants;
import database.DatabaseConnection;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import server.MakerRecipe;
import server.MakerRecipe.Custom;
import server.MakerRecipe.Material;
import server.MakerRecipe.Quest;
import server.MakerRecipe.Reward;
import server.MakerRecipes;
import server.MapleItemInformationProvider;

/**
 * The recipes of the Maker skill, see {@link MakerRecipes}. The table only holds
 * what differs from the WZ: saving a recipe as the WZ has it removes the row.
 */
final class MakerApi {

    private static final int MAX_COUNT = 9999;
    private static final int MAX_QUANTITY = 1000;
    /** Each one takes a slot of its own. */
    private static final int MAX_EQUIPS = 10;
    private static final int MAX_WEIGHT = 1_000_000;
    private static final int MAX_SKILL_LEVEL = 3;

    private MakerApi() {
    }

    static void register(final Router r) {
        r.get("/api/maker", req -> list());
        r.put("/api/maker/{itemid}", req -> save(item(req), req.bodyObject()));
        r.delete("/api/maker/{itemid}", req -> delete(item(req)));
    }

    private static int item(final Router.Request req) {
        try {
            return Integer.parseInt(req.param("itemid"));
        } catch (final NumberFormatException e) {
            throw new Router.HttpError(400, "道具代碼必須是整數");
        }
    }

    private static List<Object> list() {
        final Set<Integer> items = new TreeSet<>(MakerRecipes.originals().keySet());
        items.addAll(MakerRecipes.customs().keySet());
        items.addAll(MakerRecipes.broken().keySet());
        final List<Object> out = new ArrayList<>(items.size());
        for (final int item : items) {
            out.add(row(item));
        }
        return out;
    }

    /** Null if the item has no recipe, which is what is left after an added one was deleted. */
    private static Map<String, Object> row(final int item) {
        final MakerRecipe original = MakerRecipes.original(item);
        final Custom custom = MakerRecipes.customs().get(item);
        final String problem = MakerRecipes.broken().get(item);
        if (original == null && custom == null && problem == null) {
            return null;
        }
        final MakerRecipe recipe = custom != null ? custom.recipe() : original != null ? original
                : new MakerRecipe(item, 0, 0, 1, 0, 1, 0, 0, 0, 0, List.of(), List.of(), List.of());
        final MakerRecipe conditions = original == null ? recipe : original;
        return Json.obj("itemid", item, "itemName", Names.item(item),
                "original", original != null, "changed", custom != null || problem != null,
                "enabled", custom == null ? original != null : custom.enabled(),
                // Why the saved row isn't in use
                "problem", problem,
                "jobs", recipe.jobs(), "req_level", recipe.reqLevel(), "skill_level", recipe.skillLevel(),
                "meso", recipe.meso(), "quantity", recipe.quantity(), "tuc", recipe.tuc(),
                "catalyst", recipe.catalyst(), "catalystName", recipe.catalyst() == 0 ? null : Names.item(recipe.catalyst()),
                "equip", equip(item),
                "conditions", hasConditions(recipe), "conditionText", describeConditions(conditions),
                "materials", recipe.materials().stream().map(m -> Json.obj("itemid", m.itemId(),
                        "itemName", Names.item(m.itemId()), "count", m.count())).toList(),
                "rewards", recipe.rewards().stream().map(w -> Json.obj("itemid", w.itemId(),
                        "itemName", Names.item(w.itemId()), "count", w.count(), "weight", w.weight())).toList());
    }

    private static boolean hasConditions(final MakerRecipe recipe) {
        return recipe.reqItem() > 0 || recipe.reqEquip() > 0 || !recipe.quests().isEmpty();
    }

    private static List<String> describeConditions(final MakerRecipe recipe) {
        final List<String> out = new ArrayList<>();
        if (recipe.reqItem() > 0) {
            out.add("持有「" + label(recipe.reqItem()) + "」");
        }
        if (recipe.reqEquip() > 0) {
            out.add("穿戴「" + label(recipe.reqEquip()) + "」");
        }
        for (final Quest quest : recipe.quests()) {
            out.add("任務 " + quest.questId() + switch (quest.state()) {
                case 1 -> " 進行中";
                case 2 -> " 已完成";
                case 3 -> " 進行中或已完成";
                default -> " 還沒開始";
            });
        }
        return out;
    }

    private static Map<String, Object> save(final int item, final Map<String, Object> body) throws SQLException {
        final MapleItemInformationProvider ii = MapleItemInformationProvider.getInstance();
        if (!ii.itemFileExists(item)) {
            throw new Router.HttpError(400, "這個版本沒有道具 " + item);
        }
        // They need an id of their own, which the cash shop gives them
        if (ii.isCash(item)) {
            throw new Router.HttpError(400, "點數道具不能用強化合成製作");
        }
        final boolean enabled = Boolean.TRUE.equals(body.get("enabled"));
        final MakerRecipe original = MakerRecipes.original(item);
        final MakerRecipe recipe = recipe(item, body, original);
        if (enabled && recipe.equals(original)) {
            remove(item);
        } else {
            try (Connection con = DatabaseConnection.getConnection();
                 PreparedStatement ps = con.prepareStatement("REPLACE INTO maker_recipes (itemid, enabled, jobs, req_level, skill_level, "
                         + "meso, quantity, tuc, catalyst, conditions, materials, rewards) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                ps.setInt(1, item);
                ps.setBoolean(2, enabled);
                ps.setInt(3, recipe.jobs());
                ps.setInt(4, recipe.reqLevel());
                ps.setInt(5, recipe.skillLevel());
                ps.setInt(6, recipe.meso());
                ps.setInt(7, recipe.quantity());
                ps.setInt(8, recipe.tuc());
                ps.setInt(9, recipe.catalyst());
                ps.setBoolean(10, hasConditions(recipe));
                ps.setString(11, MakerRecipe.formatMaterials(recipe.materials()));
                ps.setString(12, MakerRecipe.formatRewards(recipe.rewards()));
                ps.executeUpdate();
            }
        }
        MakerRecipes.load();
        return row(item);
    }

    /** Back to the recipe of the WZ, or away if the WZ has none. */
    private static Map<String, Object> delete(final int item) throws SQLException {
        if (remove(item) == 0) {
            throw new Router.HttpError(404, "這個配方沒有修改過");
        }
        MakerRecipes.load();
        return Json.obj("ok", true, "id", item);
    }

    private static int remove(final int item) throws SQLException {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("DELETE FROM maker_recipes WHERE itemid = ?")) {
            ps.setInt(1, item);
            return ps.executeUpdate();
        }
    }

    /* ------------------------------------------------------------------ */
    /* Checks                                                               */
    /* ------------------------------------------------------------------ */

    private static MakerRecipe recipe(final int item, final Map<String, Object> body, final MakerRecipe original) {
        final boolean equip = equip(item);
        final List<Reward> rewards = new ArrayList<>();
        for (final Map<?, ?> row : rows(body, "rewards", "隨機結果", MakerRecipe.MAX_REWARDS)) {
            final int id = existing(row, "隨機結果");
            rewards.add(new Reward(id, number(row, "count", "「" + label(id) + "」的數量", 1, equip(id) ? MAX_EQUIPS : MAX_QUANTITY),
                    number(row, "weight", "「" + label(id) + "」的權重", 1, MAX_WEIGHT)));
        }
        final List<Material> materials = new ArrayList<>();
        final Set<Integer> seen = new HashSet<>();
        for (final Map<?, ?> row : rows(body, "materials", "材料", MakerRecipe.MAX_MATERIALS)) {
            final int id = existing(row, "材料");
            if (!seen.add(id)) {
                throw new Router.HttpError(400, "材料「" + label(id) + "」重複了");
            }
            materials.add(new Material(id, number(row, "count", "「" + label(id) + "」的數量", 1, MAX_COUNT)));
        }
        if (materials.isEmpty()) {
            throw new Router.HttpError(400, "至少要有一種材料");
        }
        // Only equipment that is really given has stats to change
        final boolean stats = equip && rewards.isEmpty();
        final int catalyst = stats ? number(body, "catalyst", "觸媒", 0, Integer.MAX_VALUE) : 0;
        if (catalyst > 0 && !MapleItemInformationProvider.getInstance().itemFileExists(catalyst)) {
            throw new Router.HttpError(400, "這個版本沒有道具 " + catalyst);
        }
        final boolean conditions = original != null && !Boolean.FALSE.equals(body.get("conditions"));
        return new MakerRecipe(item, number(body, "jobs", "職業", 0, MakerRecipe.ALL_JOBS),
                number(body, "req_level", "角色等級", 0, MakerRecipe.MAX_LEVEL),
                number(body, "skill_level", "技能等級", 1, MAX_SKILL_LEVEL),
                number(body, "meso", "手續費", 0, MakerRecipe.MAX_MESO),
                number(body, "quantity", "製作數量", 1, equip ? MAX_EQUIPS : MAX_QUANTITY),
                stats ? number(body, "tuc", "強化寶石數量", 0, MakerRecipe.MAX_GEMS) : 0, catalyst,
                conditions ? original.reqItem() : 0, conditions ? original.reqEquip() : 0,
                conditions ? original.quests() : List.of(), materials, rewards);
    }

    private static List<Map<?, ?>> rows(final Map<String, Object> body, final String key, final String label, final int max) {
        if (!(body.get(key) instanceof List<?> raw)) {
            throw new Router.HttpError(400, "缺少 " + key);
        }
        if (raw.size() > max) {
            throw new Router.HttpError(400, label + "最多 " + max + " 種");
        }
        final List<Map<?, ?>> rows = new ArrayList<>();
        for (final Object row : raw) {
            if (!(row instanceof Map<?, ?> map)) {
                throw new Router.HttpError(400, label + "的格式不正確");
            }
            rows.add(map);
        }
        return rows;
    }

    private static int existing(final Map<?, ?> row, final String label) {
        final int id = number(row, "itemid", label + "的道具代碼", 1, Integer.MAX_VALUE);
        if (!MapleItemInformationProvider.getInstance().itemFileExists(id)) {
            throw new Router.HttpError(400, label + "：這個版本沒有道具 " + id);
        }
        return id;
    }

    private static boolean equip(final int item) {
        return ItemConstants.getInventoryType(item) == MapleInventoryType.EQUIP;
    }

    private static String label(final int item) {
        final String name = Names.item(item);
        return name == null ? String.valueOf(item) : name;
    }

    private static int number(final Map<?, ?> body, final String key, final String label, final int min, final int max) {
        final int value;
        try {
            value = new BigDecimal(String.valueOf(body.get(key)).trim()).intValueExact();
        } catch (final ArithmeticException | NumberFormatException e) {
            throw new Router.HttpError(400, label + "必須是整數");
        }
        if (value < min || value > max) {
            throw new Router.HttpError(400, label + (max == Integer.MAX_VALUE ? "不正確" : "範圍 " + min + "–" + max));
        }
        return value;
    }
}
