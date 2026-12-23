package server.panel;

import client.inventory.MapleInventoryType;
import constants.ItemConstants;
import database.DatabaseConnection;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import server.Gachapon;
import server.MapleItemInformationProvider;

/**
 * The machines of {@link Gachapon} with their prizes. A machine is saved as a
 * whole, because the chances of its prizes only make sense together.
 */
final class GachaponApi {

    private static final int MAX_PRIZES = 1000;
    private static final int MAX_QUANTITY = 1000;
    /** Each one takes a slot of its own. */
    private static final int MAX_SINGLE = 10;

    private GachaponApi() {
    }

    static void register(final Router r) {
        r.get("/api/gachapon", req -> list());
        r.post("/api/gachapon", req -> create(req.bodyObject()));
        r.get("/api/gachapon/{npcid}", req -> read(npc(req)));
        r.put("/api/gachapon/{npcid}", req -> save(npc(req), req.bodyObject()));
        r.delete("/api/gachapon/{npcid}", req -> delete(npc(req)));
    }

    private static int npc(final Router.Request req) {
        try {
            return Integer.parseInt(req.param("npcid"));
        } catch (final NumberFormatException e) {
            throw new Router.HttpError(400, "NPC 代碼必須是整數");
        }
    }

    private static List<Object> list() throws SQLException {
        final List<Object> out = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT m.*, (SELECT COUNT(*) FROM gachapon_prizes p WHERE p.npcid = m.npcid) AS prizes "
                     + "FROM gachapon_machines m ORDER BY m.npcid");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                out.add(machine(rs, rs.getInt("prizes")));
            }
        }
        return out;
    }

    /** @param prizes how many, or the prizes themselves */
    private static Map<String, Object> machine(final ResultSet rs, final Object prizes) throws SQLException {
        final int npc = rs.getInt("npcid");
        final int ticket = rs.getInt("ticket");
        return Json.obj("npcid", npc, "npcName", Names.npc(npc), "name", rs.getString("name"),
                "ticket", ticket, "ticketName", Names.item(ticket), "ticket_count", rs.getInt("ticket_count"),
                "min_level", rs.getInt("min_level"), "max_level", rs.getInt("max_level"),
                "enabled", rs.getBoolean("enabled"),
                // What the NPC does while the machine is off
                "script", Files.isRegularFile(ScriptsApi.ROOT.resolve("npc").resolve(npc + ".js")),
                "prizes", prizes);
    }

    private static Map<String, Object> read(final int npc) throws SQLException {
        try (Connection con = DatabaseConnection.getConnection()) {
            final List<Object> prizes = new ArrayList<>();
            try (PreparedStatement ps = con.prepareStatement("SELECT * FROM gachapon_prizes WHERE npcid = ? ORDER BY id")) {
                ps.setInt(1, npc);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        final int item = rs.getInt("itemid");
                        final int chance = rs.getInt("chance");
                        prizes.add(Json.obj("itemid", item, "itemName", Names.item(item), "chance", rs.wasNull() ? null : chance,
                                "quantity", rs.getInt("quantity"), "announce", rs.getBoolean("announce"),
                                "missing", !MapleItemInformationProvider.getInstance().itemFileExists(item)));
                    }
                }
            }
            try (PreparedStatement ps = con.prepareStatement("SELECT * FROM gachapon_machines WHERE npcid = ?")) {
                ps.setInt(1, npc);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new Router.HttpError(404, "找不到這台轉蛋機");
                    }
                    return machine(rs, prizes);
                }
            }
        }
    }

    private static Map<String, Object> create(final Map<String, Object> body) throws SQLException {
        final int npc = number(body, "npcid", "NPC 代碼", 1, Integer.MAX_VALUE);
        if (Names.npc(npc) == null) {
            throw new Router.HttpError(400, "找不到這個 NPC：" + npc);
        }
        final String name = name(body);
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("INSERT IGNORE INTO gachapon_machines (npcid, name, enabled) VALUES (?, ?, 0)")) {
            ps.setInt(1, npc);
            ps.setString(2, name);
            if (ps.executeUpdate() == 0) {
                throw new Router.HttpError(409, "這個 NPC 已經是轉蛋機");
            }
        }
        Gachapon.load();
        return read(npc);
    }

    private static Map<String, Object> save(final int npc, final Map<String, Object> body) throws SQLException {
        final String name = name(body);
        final int ticket = number(body, "ticket", "轉蛋券", 1, Integer.MAX_VALUE);
        if (!exists(ticket) || single(ticket)) {
            throw new Router.HttpError(400, "這個道具不能當轉蛋券：" + ticket);
        }
        final int ticketCount = number(body, "ticket_count", "轉蛋券數量", 1, MAX_QUANTITY);
        final int minLevel = number(body, "min_level", "最低等級", 0, 999);
        final int maxLevel = number(body, "max_level", "最高等級", 0, 999);
        if (maxLevel > 0 && minLevel > maxLevel) {
            throw new Router.HttpError(400, "最低等級不能高於最高等級");
        }
        final List<Gachapon.Prize> prizes = prizes(body.get("prizes"));
        try (Connection con = DatabaseConnection.getConnection()) {
            con.setAutoCommit(false);
            try {
                try (PreparedStatement ps = con.prepareStatement("SELECT 1 FROM gachapon_machines WHERE npcid = ? FOR UPDATE")) {
                    ps.setInt(1, npc);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new Router.HttpError(404, "找不到這台轉蛋機");
                        }
                    }
                }
                try (PreparedStatement ps = con.prepareStatement("UPDATE gachapon_machines SET name = ?, ticket = ?, ticket_count = ?, "
                        + "min_level = ?, max_level = ?, enabled = ? WHERE npcid = ?")) {
                    ps.setString(1, name);
                    ps.setInt(2, ticket);
                    ps.setInt(3, ticketCount);
                    ps.setInt(4, minLevel);
                    ps.setInt(5, maxLevel);
                    ps.setBoolean(6, Boolean.TRUE.equals(body.get("enabled")));
                    ps.setInt(7, npc);
                    ps.executeUpdate();
                }
                deletePrizes(con, npc);
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO gachapon_prizes (npcid, itemid, quantity, chance, announce) VALUES (?, ?, ?, ?, ?)")) {
                    for (final Gachapon.Prize prize : prizes) {
                        ps.setInt(1, npc);
                        ps.setInt(2, prize.itemId());
                        ps.setInt(3, prize.quantity());
                        if (prize.chance() == null) {
                            ps.setNull(4, Types.INTEGER);
                        } else {
                            ps.setInt(4, prize.chance());
                        }
                        ps.setBoolean(5, prize.announce());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
                con.commit();
            } catch (final SQLException | RuntimeException e) {
                con.rollback();
                throw e;
            } finally {
                con.setAutoCommit(true);
            }
        }
        Gachapon.load();
        return read(npc);
    }

    private static Map<String, Object> delete(final int npc) throws SQLException {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("DELETE FROM gachapon_machines WHERE npcid = ?")) {
            ps.setInt(1, npc);
            if (ps.executeUpdate() == 0) {
                throw new Router.HttpError(404, "找不到這台轉蛋機");
            }
            deletePrizes(con, npc);
        }
        Gachapon.load();
        return Json.obj("ok", true, "id", npc);
    }

    private static void deletePrizes(final Connection con, final int npc) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement("DELETE FROM gachapon_prizes WHERE npcid = ?")) {
            ps.setInt(1, npc);
            ps.executeUpdate();
        }
    }

    /* ------------------------------------------------------------------ */
    /* Checks                                                               */
    /* ------------------------------------------------------------------ */

    private static List<Gachapon.Prize> prizes(final Object raw) {
        if (!(raw instanceof List<?> rows)) {
            throw new Router.HttpError(400, "缺少 prizes");
        }
        if (rows.size() > MAX_PRIZES) {
            throw new Router.HttpError(400, "一台轉蛋機最多 " + MAX_PRIZES + " 個獎品");
        }
        final List<Gachapon.Prize> prizes = new ArrayList<>();
        final Set<List<Integer>> seen = new HashSet<>();
        for (final Object row : rows) {
            if (!(row instanceof Map<?, ?> prize)) {
                throw new Router.HttpError(400, "獎品的格式不正確");
            }
            final int item = number(prize, "itemid", "道具代碼", 1, Integer.MAX_VALUE);
            if (!exists(item)) {
                throw new Router.HttpError(400, "這個版本沒有道具 " + item + "，請先移除");
            }
            final String label = Names.item(item) == null ? String.valueOf(item) : Names.item(item);
            final int quantity = number(prize, "quantity", "「" + label + "」的數量", 1, single(item) ? MAX_SINGLE : MAX_QUANTITY);
            if (!seen.add(List.of(item, quantity))) {
                throw new Router.HttpError(400, "「" + label + "」重複了");
            }
            prizes.add(new Gachapon.Prize(item, quantity,
                    prize.get("chance") == null ? null : number(prize, "chance", "「" + label + "」的機率", 1, Gachapon.TOTAL),
                    Boolean.TRUE.equals(prize.get("announce"))));
        }
        final String problem = chanceProblem(prizes);
        if (problem != null) {
            throw new Router.HttpError(400, problem);
        }
        return prizes;
    }

    static String chanceProblem(final List<Gachapon.Prize> prizes) {
        if (prizes.isEmpty()) {
            return null;
        }
        final long fixed = prizes.stream().filter(p -> p.chance() != null).mapToLong(Gachapon.Prize::chance).sum();
        final boolean shared = prizes.stream().anyMatch(p -> p.chance() == null);
        final String sum = "指定的機率加起來是 " + BigDecimal.valueOf(fixed, 4).stripTrailingZeros().toPlainString() + "%，";
        if (fixed > Gachapon.TOTAL) {
            return sum + "不能超過 100%";
        }
        if (shared && fixed == Gachapon.TOTAL) {
            return sum + "沒有剩下的機率可以分給留空的獎品";
        }
        if (!shared && fixed < Gachapon.TOTAL) {
            return sum + "必須剛好 100%，或讓至少一個獎品的機率留空";
        }
        return null;
    }

    private static boolean exists(final int item) {
        return MapleItemInformationProvider.getInstance().itemFileExists(item);
    }

    private static boolean single(final int item) {
        return ItemConstants.getInventoryType(item) == MapleInventoryType.EQUIP || ItemConstants.isPet(item);
    }

    private static String name(final Map<String, Object> body) {
        final String name = body.get("name") == null ? "" : String.valueOf(body.get("name")).trim();
        if (name.isEmpty() || name.length() > 50) {
            throw new Router.HttpError(400, "名稱要 1–50 個字");
        }
        if (!ScriptsApi.unencodable(name).isEmpty()) {
            throw new Router.HttpError(400, "名稱有客戶端無法顯示的字（BIG5 沒有的字）");
        }
        return name;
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
