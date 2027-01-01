package database;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Changes what an existing database already has. {@link SchemaCheck} only adds
 * missing tables, views and columns; everything else - another column type, new
 * rows in an old table, a corrected view, a removal - is a {@link Step} here.
 *
 * <p>The table {@code schema_version} holds one row for every step that was
 * done, and the highest one is the version of the database. A database without
 * the table is older than this class and has version 0. A new database is built
 * from {@code sql/twmsv113.sql}, which is always up to date, so that file writes
 * the latest version itself and no step runs.
 *
 * <h2>Adding a step</h2>
 *
 * <ol>
 * <li>Change {@code sql/twmsv113.sql} to what the result should be. It stays the
 * only SQL file and the only description of the database.
 * <li>Add a step at the end of {@link #STEPS} that brings an existing database
 * there, and write its number into the {@code INSERT} of {@code schema_version}
 * in the file. A test compares the two.
 * </ol>
 *
 * <p>Never change, reorder or remove a step that was released.
 *
 * <p><b>A step must do no harm if its result is already there.</b> Missing
 * tables and columns are added from the current file before the first step, so
 * a table can be newer than the step that changes it. MySQL also commits every
 * {@code ALTER} at once, so a step that failed half-way starts again from the
 * beginning. And it must keep what the administrator has changed.
 *
 * <p>The steps run with the session settings of {@link SchemaCheck}: zero dates
 * allowed, UTC, foreign keys not checked.
 */
final class DatabaseUpgrade {

    private static final System.Logger LOG = System.getLogger(DatabaseUpgrade.class.getName());

    static final String TABLE = "schema_version";

    @FunctionalInterface
    interface Action {

        void run(Statement st) throws SQLException;
    }

    record Step(int version, String description, Action action) {
    }

    static final List<Step> STEPS = List.of(
            new Step(1, "帳號的生日和暫時封鎖不再使用零日期", st -> {
                // First the columns: they were NOT NULL
                st.execute("ALTER TABLE accounts MODIFY `birthday` date NULL DEFAULT NULL, "
                        + "MODIFY `tempban` timestamp NULL DEFAULT NULL");
                st.execute("UPDATE accounts SET birthday = NULL WHERE birthday = '0000-00-00'");
                // 1970-01-02 is what the panel writes for "not banned"
                st.execute("UPDATE accounts SET tempban = NULL WHERE tempban < '1970-01-03 00:00:00'");
            }),
            new Step(2, "修正違規紀錄的檢視表", st -> {
                // SchemaCheck creates them again afterwards
                st.execute("DROP VIEW IF EXISTS readable_cheatlog, readable_last_hour_cheatlog");
            }),
            new Step(3, "加入楓葉的全域掉落", st -> {
                st.execute("INSERT INTO drop_data_global (continent, dropType, itemid, minimum_quantity, "
                        + "maximum_quantity, questid, chance, comments) "
                        + "SELECT -1, 0, 4001126, 1, 1, 0, 100000, '楓葉：NPC 9010000、9330012 兌換用' FROM DUAL "
                        + "WHERE NOT EXISTS (SELECT 1 FROM drop_data_global WHERE itemid = 4001126)");
            }),
            new Step(4, "玩家 NPC 的編號不可重複（MySQL 8.4 需要）", DatabaseUpgrade::makeScriptIdUnique),
            new Step(5, "轉蛋機改由管理面板設定", DatabaseUpgrade::keepOwnGachapon),
            new Step(6, "補上沒有來源的任務道具", DatabaseUpgrade::addQuestDrops),
            new Step(7, "補上少林寺與寵物訓練的任務道具", DatabaseUpgrade::addShaolinAndPetItems),
            new Step(8, "補齊二轉考場的任務道具", st -> addDrops(st, DatabaseUpgrade.SECOND_JOB_DROPS)));

    static final int LATEST = STEPS.getLast().version();

    private DatabaseUpgrade() {
    }

    /** Startup must not go on. The message is for the administrator. */
    static final class UpgradeException extends RuntimeException {

        private static final long serialVersionUID = 1L;

        UpgradeException(final String message, final Throwable cause) {
            super(message, cause);
        }
    }

    /**
     * Finds out how old the database is and makes a backup if steps are due.
     * Has to run before {@link SchemaCheck} adds anything, both for the backup
     * and because the file's {@code INSERT} would otherwise declare an old
     * database to be up to date.
     *
     * @param create the {@code CREATE TABLE} of {@link #TABLE}
     * @return the version, or {@link #LATEST} for a database that is still empty
     */
    static int prepare(final Connection con, final String create) {
        try (Statement st = con.createStatement()) {
            if (count(st, "SELECT COUNT(*) FROM information_schema.TABLES "
                    + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_TYPE = 'BASE TABLE'") == 0) {
                return LATEST;
            }
            final boolean known = count(st, "SELECT COUNT(*) FROM information_schema.TABLES "
                    + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = '" + TABLE + "'") > 0;
            final int version = known ? count(st, "SELECT COALESCE(MAX(version), 0) FROM " + TABLE) : 0;
            if (version > LATEST) {
                throw new UpgradeException("資料庫是第 " + version + " 版，但這個伺服器只認得到第 " + LATEST
                        + " 版。請使用較新的伺服器，或還原升級前的備份。", null);
            }
            if (version < LATEST) {
                LOG.log(System.Logger.Level.INFO, "[資料庫] 資料庫需要從第 " + version + " 版升級到第 " + LATEST + " 版。");
                backup(con, version);
            }
            if (!known) {
                st.execute(create);
            }
            return version;
        } catch (final SQLException e) {
            throw new UpgradeException("無法確認資料庫的版本：" + e.getMessage(), e);
        }
    }

    private static void backup(final Connection con, final int version) throws SQLException {
        try {
            final Path file = DatabaseBackup.write(con, version);
            if (file == null) {
                LOG.log(System.Logger.Level.WARNING, "[資料庫] 這台電腦上找不到資料庫的 mysqldump，沒有備份就直接升級。");
            } else {
                LOG.log(System.Logger.Level.INFO, "[資料庫] 已備份到 " + file);
            }
        } catch (final IOException e) {
            throw new UpgradeException("升級前的備份失敗，資料庫沒有更動：" + e.getMessage(), e);
        }
    }

    /** @return whether anything was done, in which case the schema has to be checked again */
    static boolean run(final Connection con, final int version) {
        boolean changed = false;
        for (final Step step : STEPS) {
            if (step.version() <= version) {
                continue;
            }
            try (Statement st = con.createStatement();
                 PreparedStatement done = con.prepareStatement(
                         "INSERT INTO " + TABLE + " (version, description) VALUES (?, ?)")) {
                step.action().run(st);
                done.setInt(1, step.version());
                done.setString(2, step.description());
                done.executeUpdate();
            } catch (final SQLException e) {
                throw new UpgradeException("升級到第 " + step.version() + " 版失敗（" + step.description() + "）："
                        + e.getMessage(), e);
            }
            LOG.log(System.Logger.Level.INFO, "[資料庫] 已升級到第 " + step.version() + " 版：" + step.description());
            changed = true;
        }
        return changed;
    }

    private static void makeScriptIdUnique(final Statement st) throws SQLException {
        final String index = "SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() "
                + "AND TABLE_NAME = 'playernpcs' AND INDEX_NAME = 'scriptid'";
        if (count(st, index + " AND NON_UNIQUE = 0") > 0) {
            return;
        }
        if (count(st, "SELECT COUNT(*) - COUNT(DISTINCT scriptid) FROM playernpcs") > 0) {
            // Only matters for a database that lacks playernpcs_equip, so it is no reason to stop
            LOG.log(System.Logger.Level.WARNING, "[資料庫] playernpcs 有重複的 scriptid，略過這一項。");
            return;
        }
        st.execute("ALTER TABLE playernpcs " + (count(st, index) > 0 ? "DROP INDEX scriptid, " : "")
                + "ADD UNIQUE KEY scriptid (scriptid)");
    }

    /**
     * The scripts of these machines are no longer shipped, and an update removes
     * them - except for those the administrator has changed. Such a script must
     * go on working, so its machine is switched off.
     */
    private static void keepOwnGachapon(final Statement st) throws SQLException {
        final List<Integer> own = new ArrayList<>();
        try (ResultSet rs = st.executeQuery("SELECT npcid FROM gachapon_machines WHERE enabled = 1")) {
            while (rs.next()) {
                if (Files.isRegularFile(Path.of("Libs", "scripts", "npc", rs.getInt(1) + ".js"))) {
                    own.add(rs.getInt(1));
                }
            }
        }
        for (final int npc : own) {
            st.execute("UPDATE gachapon_machines SET enabled = 0 WHERE npcid = " + npc);
        }
        if (!own.isEmpty()) {
            LOG.log(System.Logger.Level.INFO, "[資料庫] 這些轉蛋機有自己修改過的腳本，會繼續使用腳本："
                    + own + "。要改用面板的設定，請到「轉蛋機」頁啟用。");
        }
    }

    /**
     * Quest items that nothing dropped, so the quests could not be finished. The monster is the one the text of
     * the quest names, and only a player on the quest sees the item. Each row: monster, item, quest, chance.
     */
    private static final int[][] QUEST_DROPS = {
            {1210103, 4032137, 20711, 500000},
            {1210103, 4032139, 20713, 400000},
            {2230110, 4032146, 20722, 50000},
            {2230111, 4032147, 20723, 50000},
            {1110100, 4032317, 21717, 50000},
            {1110100, 4032318, 21718, 50000},
            {9300378, 4032324, 21737, 500000},
            {5250002, 4032326, 21752, 400000},
            {3300003, 4001317, 2326, 100000},
            {9300141, 4031698, 3310, 300000},
            {8110300, 4031737, 3343, 300000},
            {7110301, 4031740, 3345, 100000},
            {7110300, 4031741, 3345, 100000}
    };

    /**
     * The monsters of Shaolin dropped nothing, so 8531 to 8534 could not be finished, and 8534 is what lets a
     * player challenge the monk (npc 9310039). Several quests ask for the same item, so everybody gets it.
     */
    private static final int[][] SHAOLIN_DROPS = {
            {9600020, 4000407, 0, 600000},
            {9600023, 4000407, 0, 600000},
            {9600024, 4000402, 0, 600000},
            {9600022, 4000402, 0, 600000},
            {9600019, 4000406, 0, 600000},
            {9600021, 4000406, 0, 600000}
    };

    // The mage rooms spawn 9000001 and 9000002, but the old dump listed 9000000 instead of 9000002.
    private static final int[][] SECOND_JOB_DROPS = {
            {9000200, 4031013, 0, 300000},
            {9000201, 4031013, 0, 300000},
            {9000001, 4031013, 0, 300000},
            {9000002, 4031013, 0, 300000},
            {9000100, 4031013, 0, 300000},
            {9000101, 4031013, 0, 300000},
            {9000300, 4031013, 0, 300000},
            {9000301, 4031013, 0, 300000},
            {9001005, 4031857, 0, 999999},
            {9001006, 4031856, 0, 999999},
            {9001011, 4032096, 20201, 700000},
            {9001011, 4032097, 20202, 700000},
            {9001011, 4032098, 20203, 700000},
            {9001011, 4032099, 20204, 700000},
            {9001011, 4032100, 20205, 700000},
            {9001012, 4032311, 21202, 999999}
    };

    private static void addShaolinAndPetItems(final Statement st) throws SQLException {
        addDrops(st, SHAOLIN_DROPS);
        // The drink for 4660 and 4661, at the pet merchant as the quests say
        st.execute("INSERT INTO shopitems (shopid, itemid, price, pitch, position, reqitem, reqitemq) "
                + "SELECT s.shopid, 4031993, 1000, 0, 0, 0, 0 FROM shops s WHERE s.npcid = 1012004 "
                + "AND NOT EXISTS (SELECT 1 FROM shopitems i WHERE i.shopid = s.shopid AND i.itemid = 4031993)");
    }

    private static void addDrops(final Statement st, final int[][] drops) throws SQLException {
        for (final int[] d : drops) {
            st.execute("INSERT INTO drop_data (dropperid, itemid, minimum_quantity, maximum_quantity, questid, chance) "
                    + "SELECT " + d[0] + ", " + d[1] + ", 1, 1, " + d[2] + ", " + d[3] + " FROM DUAL "
                    + "WHERE NOT EXISTS (SELECT 1 FROM drop_data WHERE dropperid = " + d[0]
                    + " AND itemid = " + d[1] + ")");
        }
    }

    private static void addQuestDrops(final Statement st) throws SQLException {
        addDrops(st, QUEST_DROPS);
        // The plants north of Ellinia, quest 20717
        st.execute("INSERT INTO reactordrops (reactorid, itemid, chance, questid) SELECT 1012000, 4032143, 2, 20717 "
                + "FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM reactordrops WHERE reactorid = 1012000 AND itemid = 4032143)");
    }

    private static int count(final Statement st, final String sql) throws SQLException {
        try (ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
