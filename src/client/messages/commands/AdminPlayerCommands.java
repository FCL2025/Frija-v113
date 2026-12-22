package client.messages.commands;

import client.CharacterLiveEdit;
import client.ISkill;
import client.MapleCharacter;
import constants.ServerConstants.PlayerGMRank;
import client.MapleClient;
import client.MapleDisease;
import client.MapleStat;
import client.PlayerStats;
import client.SkillFactory;
import client.messages.CommandProcessorUtil;
import constants.GameConstants;
import database.DatabaseConnection;
import handling.cashshop.CashShopServer;
import handling.channel.ChannelServer;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import server.MapleItemInformationProvider;
import server.MaxLevel;
import server.life.MobSkillFactory;
import server.quest.MapleQuest;
import tools.StringUtil;
import tools.packet.CharacterPacket;

/**
 * ADMIN 指令：玩家狀態、能力值、職業、任務、封鎖與踢人。由 AdminCommand 拆出。
 *
 * @author Emilyx3
 */
public class AdminPlayerCommands {

    /** 新角色的四項能力值。 */
    private static final int MIN_STAT = 4;

    /**
     * The "banned until" stamp echoed back to the GM who ran {@code !tempban}.
     * Same short date + short time in the default FORMAT locale that the
     * {@code DateFormat.getInstance()} this replaces produced, but immutable, so
     * unlike a shared {@code SimpleDateFormat} it is safe to hold in a static.
     */
    private static final DateTimeFormatter TEMPBAN_UNTIL =
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT);

    public static PlayerGMRank getPlayerLevelRequired() {
        return PlayerGMRank.ADMIN;
    }

    @CommandInfo(category = CommandCategory.CHARACTER, value = "將自己的 HP 和 MP 降到 1。")
    public static class LowHP extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            c.getPlayer().getStat().setHp((short) 1);
            c.getPlayer().getStat().setMp((short) 1);
            c.getPlayer().updateSingleStat(MapleStat.HP, 1);
            c.getPlayer().updateSingleStat(MapleStat.MP, 1);
            return 0;
        }
    }

    @CommandInfo(category = CommandCategory.CHARACTER, value = "補滿自己的 HP 和 MP。")
    public static class Heal extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            c.getPlayer().getStat().setHp(c.getPlayer().getStat().getCurrentMaxHp());
            c.getPlayer().getStat().setMp(c.getPlayer().getStat().getCurrentMaxMp());
            c.getPlayer().updateSingleStat(MapleStat.HP, c.getPlayer().getStat().getCurrentMaxHp());
            c.getPlayer().updateSingleStat(MapleStat.MP, c.getPlayer().getStat().getCurrentMaxMp());
            return 0;
        }
    }

    @CommandInfo(category = CommandCategory.PLAYER, args = "<玩家> <原因>", value = "封鎖玩家的帳號、IP 和 MAC，信箱或 IP 相同的其他帳號也會一起封鎖。")
    public static class HellBan extends Ban {

        public HellBan() {
            hellban = true;
        }
    }

    public static class Ban extends CommandExecute {

        protected boolean hellban = false;

        private String getCommand() {
            if (hellban) {
                return "HellBan";
            } else {
                return "Ban";
            }
        }

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (splitted.length < 3) {
                c.getPlayer().dropMessage(5, "[Syntax] !" + getCommand() + " <IGN> <Reason>");
                return 0;
            }
            StringBuilder sb = new StringBuilder(c.getPlayer().getName());
            sb.append(" banned ").append(splitted[1]).append(": ").append(StringUtil.joinStringFrom(splitted, 2));
            MapleCharacter target = c.getChannelServer().getPlayerStorage().getCharacterByName(splitted[1]);
            if (target != null) {
                if (c.getPlayer().getGMLevel() > target.getGMLevel() || c.getPlayer().isAdmin()) {
                    sb.append(" (IP: ").append(target.getClient().getSessionIPAddress()).append(")");
                    if (target.ban(sb.toString(), c.getPlayer().isAdmin(), false, hellban)) {
                        c.getPlayer().dropMessage(6, "[" + getCommand() + "] Successfully banned " + splitted[1] + ".");
                        return 1;
                    } else {
                        c.getPlayer().dropMessage(6, "[" + getCommand() + "] Failed to ban.");
                        return 0;
                    }
                } else {
                    c.getPlayer().dropMessage(6, "[" + getCommand() + "] May not ban GMs...");
                    return 1;
                }
            } else {
                if (MapleCharacter.ban(splitted[1], sb.toString(), false, c.getPlayer().isAdmin() ? 250 : c.getPlayer().getGMLevel(), splitted[0].equals("!hellban"))) {
                    c.getPlayer().dropMessage(6, "[" + getCommand() + "] Successfully offline banned " + splitted[1] + ".");
                    return 1;
                } else {
                    c.getPlayer().dropMessage(6, "[" + getCommand() + "] Failed to ban " + splitted[1]);
                    return 0;
                }
            }
        }
    }

    /**
     * {@code !setgm <角色名> <0-3>}: changes a character's GM level - at once
     * if they are online on any channel (the next command they type is checked
     * against the new level, and the next save stores it), or in the
     * {@code characters} row if they are not.
     */
    @CommandInfo(category = CommandCategory.PLAYER, args = "<玩家> <0-3>", value = "修改角色的 GM 等級。0 是一般玩家，1 是實習 GM，2 是 GM，3 是管理員。角色不在線上也能修改。")
    public static class SetGM extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (splitted.length < 3) {
                c.getPlayer().dropMessage(5, "[Syntax] !setgm <角色名> <等級 0～3>");
                return 0;
            }
            final int level;
            try {
                level = Integer.parseInt(splitted[2]);
            } catch (final NumberFormatException e) {
                c.getPlayer().dropMessage(5, "等級必須是 0～3 的整數。");
                return 0;
            }
            if (level < 0 || level > 3) {
                c.getPlayer().dropMessage(5, "等級必須是 0～3。");
                return 0;
            }
            for (final ChannelServer cs : ChannelServer.getAllInstances()) {
                final MapleCharacter target = cs.getPlayerStorage().getCharacterByName(splitted[1]);
                if (target != null) {
                    target.setGMLevel(level);
                    target.dropMessage(6, "你的 GM 等級已變更為 " + level + "。");
                    c.getPlayer().dropMessage(6, "[SetGM] " + target.getName() + "（頻道 " + cs.getChannel()
                            + "）的 GM 等級已即時改為 " + level + "。");
                    return 1;
                }
            }
            try (Connection con = DatabaseConnection.getConnection();
                 PreparedStatement ps = con.prepareStatement("UPDATE characters SET gm = ? WHERE name = ?")) {
                ps.setInt(1, level);
                ps.setString(2, splitted[1]);
                if (ps.executeUpdate() == 0) {
                    c.getPlayer().dropMessage(5, "[SetGM] 找不到角色 " + splitted[1] + "。");
                    return 0;
                }
            } catch (final SQLException e) {
                c.getPlayer().dropMessage(5, "[SetGM] 寫入資料庫失敗：" + e.getMessage());
                return 0;
            }
            c.getPlayer().dropMessage(6, "[SetGM] " + splitted[1] + " 不在線上，已寫入資料庫，下次登入生效。");
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.PLAYER, args = "<玩家>", value = "解除 !hellban 的封鎖，信箱或 IP 相同的帳號會一起解除。")
    public static class UnHellBan extends UnBan {

        public UnHellBan() {
            hellban = true;
        }
    }

    public static class UnBan extends CommandExecute {

        protected boolean hellban = false;

        private String getCommand() {
            if (hellban) {
                return "UnHellBan";
            } else {
                return "UnBan";
            }
        }

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (splitted.length < 2) {
                c.getPlayer().dropMessage(6, "[Syntax] !" + getCommand() + " <IGN>");
                return 0;
            }
            byte ret;
            if (hellban) {
                ret = MapleClient.unHellban(splitted[1]);
            } else {
                ret = MapleClient.unban(splitted[1]);
            }
            if (ret == -2) {
                c.getPlayer().dropMessage(6, "[" + getCommand() + "] SQL error.");
                return 0;
            } else if (ret == -1) {
                c.getPlayer().dropMessage(6, "[" + getCommand() + "] The character does not exist.");
                return 0;
            } else {
                c.getPlayer().dropMessage(6, "[" + getCommand() + "] Successfully unbanned!");

            }
            byte ret_ = MapleClient.unbanIPMacs(splitted[1]);
            if (ret_ == -2) {
                c.getPlayer().dropMessage(6, "[UnbanIP] SQL error.");
            } else if (ret_ == -1) {
                c.getPlayer().dropMessage(6, "[UnbanIP] The character does not exist.");
            } else if (ret_ == 0) {
                c.getPlayer().dropMessage(6, "[UnbanIP] No IP or Mac with that character exists!");
            } else if (ret_ == 1) {
                c.getPlayer().dropMessage(6, "[UnbanIP] IP/Mac -- one of them was found and unbanned.");
            } else if (ret_ == 2) {
                c.getPlayer().dropMessage(6, "[UnbanIP] Both IP and Macs were unbanned.");
            }
            return ret_ > 0 ? 1 : 0;
        }
    }

    @CommandInfo(category = CommandCategory.PLAYER, args = "<玩家>", value = "只解除玩家的 IP 和 MAC 封鎖，不解除帳號封鎖。")
    public static class UnbanIP extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (splitted.length < 2) {
                c.getPlayer().dropMessage(6, "[Syntax] !unbanip <IGN>");
                return 0;
            }
            byte ret = MapleClient.unbanIPMacs(splitted[1]);
            if (ret == -2) {
                c.getPlayer().dropMessage(6, "[UnbanIP] SQL error.");
            } else if (ret == -1) {
                c.getPlayer().dropMessage(6, "[UnbanIP] The character does not exist.");
            } else if (ret == 0) {
                c.getPlayer().dropMessage(6, "[UnbanIP] No IP or Mac with that character exists!");
            } else if (ret == 1) {
                c.getPlayer().dropMessage(6, "[UnbanIP] IP/Mac -- one of them was found and unbanned.");
            } else if (ret == 2) {
                c.getPlayer().dropMessage(6, "[UnbanIP] Both IP and Macs were unbanned.");
            }
            if (ret > 0) {
                return 1;
            }
            return 0;
        }
    }

    @CommandInfo(category = CommandCategory.PLAYER, args = "<玩家> <原因代碼> <天數>", value = "暫時封鎖本頻道玩家的帳號。IP 和 MAC 也會被封鎖，而且到期後不會自動解除，要用 !unbanip 解除。")
    public static class TempBan extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            final MapleCharacter victim = c.getChannelServer().getPlayerStorage().getCharacterByName(splitted[1]);
            final int reason = Integer.parseInt(splitted[2]);
            final int numDay = Integer.parseInt(splitted[3]);

            // System zone, because the GM typed "N days" meaning N local days and
            // reads the answer on a local clock. plusDays is Calendar.add(DATE, n):
            // it keeps the wall-clock time of day across a DST boundary rather
            // than adding a fixed 24 hours.
            final ZonedDateTime until = ZonedDateTime.now().plusDays(numDay);

            if (victim == null) {
                c.getPlayer().dropMessage(6, "Unable to find character");
                return 0;
            }
            victim.tempban("Temp banned by : " + c.getPlayer().getName() + "", until.toInstant(), reason, true);
            c.getPlayer().dropMessage(6, "The character " + splitted[1] + " has been successfully tempbanned till " + TEMPBAN_UNTIL.format(until));
            return 1;
        }
    }

    public static class DC extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            int level = 0;
            MapleCharacter victim;
            if (splitted[1].charAt(0) == '-') {
                level = StringUtil.countCharacters(splitted[1], 'f');
                victim = c.getChannelServer().getPlayerStorage().getCharacterByName(splitted[2]);
            } else {
                victim = c.getChannelServer().getPlayerStorage().getCharacterByName(splitted[1]);
            }
            if (level < 2 && victim != null) {
                victim.getClient().getSession().close();
                if (level >= 1) {
                    victim.getClient().disconnect(true, false);
                }
                return 1;
            } else {
                c.getPlayer().dropMessage(6, "Please use dc -f instead, or the victim does not exist.");
                return 0;
            }
        }
    }

    @CommandInfo(category = CommandCategory.PLAYER, args = "<玩家> [更多玩家]", value = "讓本頻道的玩家死亡，可以一次輸入多個名稱。")
    public static class Kill extends CommandExecute {

        public int execute(MapleClient c, String[] splitted) {
            MapleCharacter player = c.getPlayer();
            if (splitted.length < 2) {
                c.getPlayer().dropMessage(6, "Syntax: !kill <list player names>");
                return 0;
            }
            MapleCharacter victim = null;
            for (int i = 1; i < splitted.length; i++) {
                try {
                    victim = c.getChannelServer().getPlayerStorage().getCharacterByName(splitted[i]);
                } catch (Exception e) {
                    c.getPlayer().dropMessage(6, "Player " + splitted[i] + " not found.");
                }
                if (player.allowedToTarget(victim)) {
                    victim.getStat().setHp((short) 0);
                    victim.getStat().setMp((short) 0);
                    victim.updateSingleStat(MapleStat.HP, 0);
                    victim.updateSingleStat(MapleStat.MP, 0);
                }
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.CHARACTER, args = "<技能代碼> [等級] [最高等級]", value = "讓自己學會指定的技能，等級不填時為 1。")
    public static class Skill extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            return giveSkill(c, c.getPlayer(), splitted, 1, "!skill <技能代碼> [等級] [最高等級]");
        }
    }

    @CommandInfo(category = CommandCategory.CHARACTER, args = "<玩家> <數量>", value = "增加或減少本頻道玩家的名聲，數量可以是負數。")
    public static class Fame extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            MapleCharacter player = c.getPlayer();
            // 兩個參數都要有：以前檢查的是 length < 2，於是 "!fame 名字" 會在 splitted[2] 丟 AIOOBE
            if (splitted.length < 3) {
                c.getPlayer().dropMessage(6, "Syntax: !fame <player> <amount>");
                return 0;
            }
            MapleCharacter victim = c.getChannelServer().getPlayerStorage().getCharacterByName(splitted[1]);
            short fame = 0;
            try {
                fame = Short.parseShort(splitted[2]);
            } catch (NumberFormatException nfe) {
                c.getPlayer().dropMessage(6, "Invalid Number... baka.");
                return 0;
            }
            if (victim == null) {
                c.getPlayer().dropMessage(6, "找不到玩家 " + splitted[1] + "（只找本頻道）");
                return 0;
            }
            if (player.allowedToTarget(victim)) {
                // A26：addFame 以前被註解掉，這個指令只會把現有人氣重送一次，GM 送人氣完全沒有作用。
                // 名聲是 16 位元（DB 讀 getShort、封包 writeShort），直接相加會在 32767 溢位成負數，
                // 所以比照玩家互給人氣的 PlayersHandler 夾在 ±30000 內。
                final int current = victim.getFame();
                final int clamped = Math.max(-30000, Math.min(30000, current + fame));
                victim.addFame(clamped - current);
                victim.updateSingleStat(MapleStat.FAME, victim.getFame());
                c.getPlayer().dropMessage(6, victim.getName() + " 的名聲：" + current + " → " + victim.getFame());
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.CHARACTER, value = "補滿目前地圖上所有人的 HP 和 MP。")
    public static class HealHere extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            MapleCharacter player = c.getPlayer();
            for (MapleCharacter mch : player.getMap().getCharacters()) {
                if (mch != null) {
                    mch.getStat().setHp(mch.getStat().getMaxHp());
                    mch.updateSingleStat(MapleStat.HP, mch.getStat().getMaxHp());
                    mch.getStat().setMp(mch.getStat().getMaxMp());
                    mch.updateSingleStat(MapleStat.MP, mch.getStat().getMaxMp());
                }
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.CHARACTER, value = "開啟或關閉自己的無敵狀態。")
    public static class Invincible extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            MapleCharacter player = c.getPlayer();
            if (player.isInvincible()) {
                player.setInvincible(false);
                player.dropMessage(6, "無敵已經關閉");
            } else {
                player.setInvincible(true);
                player.dropMessage(6, "無敵已經開啟.");
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.CHARACTER, args = "<玩家> <技能代碼> [等級] [最高等級]", value = "讓玩家學會指定的技能，等級不填時為 1。")
    public static class GiveSkill extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            final String usage = "!giveskill <玩家> <技能代碼> [等級] [最高等級]";
            if (splitted.length < 3) {
                c.getPlayer().dropMessage(6, "用法：" + usage);
                return 0;
            }
            final MapleCharacter victim = CommandProcessorUtil.findPlayer(c, splitted[1]);
            return victim == null ? 0 : giveSkill(c, victim, splitted, 2, usage);
        }
    }

    private static int giveSkill(final MapleClient c, final MapleCharacter target, final String[] splitted,
            final int position, final String usage) {
        final Integer id = CommandProcessorUtil.getIntArg(c, splitted, position, 0, Integer.MAX_VALUE, usage);
        if (id == null) {
            return 0;
        }
        final ISkill skill = SkillFactory.getSkill(id);
        if (skill == null) {
            c.getPlayer().dropMessage(6, "技能 " + id + " 不存在。");
            return 0;
        }
        final int level = Math.min(CommandProcessorUtil.getOptionalIntArg(splitted, position + 1, 1), skill.getMaxLevel());
        final byte masterlevel = (byte) CommandProcessorUtil.getOptionalIntArg(splitted, position + 2, 1);
        target.changeSkillLevel(skill, (byte) level, masterlevel);
        return 1;
    }

    /** 所有職業的技能全滿，包含管理員與活動技能。 */
    @CommandInfo(category = CommandCategory.CHARACTER, value = "將所有職業的技能全部加滿，包含管理員和活動技能。")
    public static class MaxSkills extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            final int count = c.getPlayer().maxAllSkills();
            c.getPlayer().dropMessage(6, "所有技能已全滿，共 " + count + " 個。");
            return 1;
        }
    }

    /** 目前職業線的技能全滿，包含初心者技能。 */
    @CommandInfo(category = CommandCategory.CHARACTER, value = "將目前職業線的技能全部加滿，包含初心者技能。")
    public static class MaxSkillsByJob extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            final int count = c.getPlayer().maxSkillsByJob();
            c.getPlayer().dropMessage(6, "職業技能已全滿，共 " + count + " 個。");
            return 1;
        }
    }

    /** 同 {@link MaxSkillsByJob}，但不動初心者技能。 */
    @CommandInfo(category = CommandCategory.CHARACTER, value = "將目前職業線的技能全部加滿，不包含初心者技能。")
    public static class MaxSkillsByJob2 extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            final int count = c.getPlayer().maxSkillsByJobExceptBeginner();
            c.getPlayer().dropMessage(6, "職業技能（不含初心者）已全滿，共 " + count + " 個。");
            return 1;
        }
    }

    /** 移除自己的所有技能。 */
    @CommandInfo(category = CommandCategory.CHARACTER, value = "清除自己的所有技能。")
    public static class ClearSkills extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            final int count = c.getPlayer().clearSkills();
            c.getPlayer().dropMessage(6, "技能已全部清除，共 " + count + " 個。");
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.CHARACTER, args = "[點數]", value = "設定自己目前職業剩餘的技能點數，不填時為 1。")
    public static class SP extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            c.getPlayer().setRemainingSp(CommandProcessorUtil.getOptionalIntArg(splitted, 1, 1));
            c.send(CharacterPacket.updateSp(c.getPlayer(), false));
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.CHARACTER, args = "<點數>", value = "設定自己剩餘的能力點數。")
    public static class AP extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            final Integer ap = CommandProcessorUtil.getIntArg(c, splitted, 1, 0, Short.MAX_VALUE, "!ap <點數>");
            if (ap == null) {
                return 0;
            }
            c.getPlayer().setRemainingAp(ap.shortValue());
            c.getPlayer().updateSingleStat(MapleStat.AVAILABLEAP, ap);
            return 1;
        }
    }

    /** 直接設定自己的單項能力值。 */
    public abstract static class SetStat extends CommandExecute {

        private final String column;
        private final String label;
        private final int min;
        private final int max;

        SetStat(final String column, final String label, final int min, final int max) {
            this.column = column;
            this.label = label;
            this.min = min;
            this.max = max;
        }

        @Override
        public int execute(MapleClient c, String[] splitted) {
            final Integer value = CommandProcessorUtil.getIntArg(c, splitted, 1, min, max, splitted[0] + " <數值>");
            if (value == null) {
                return 0;
            }
            CharacterLiveEdit.apply(c.getPlayer(), Map.of(column, value));
            if (column.startsWith("max")) { // 改上限時順便補滿，setHp / setMp 會夾在實際上限
                CharacterLiveEdit.apply(c.getPlayer(), Map.of(column.substring(3), max));
            }
            c.getPlayer().dropMessage(6, label + "已設為 " + value + "。");
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.CHARACTER, args = "<數值>", value = "設定自己的力量。")
    public static class Str extends SetStat {

        public Str() {
            super("str", "力量", MIN_STAT, Short.MAX_VALUE);
        }
    }

    @CommandInfo(category = CommandCategory.CHARACTER, args = "<數值>", value = "設定自己的敏捷。")
    public static class Dex extends SetStat {

        public Dex() {
            super("dex", "敏捷", MIN_STAT, Short.MAX_VALUE);
        }
    }

    @CommandInfo(category = CommandCategory.CHARACTER, args = "<數值>", value = "設定自己的智力。")
    public static class Int extends SetStat {

        public Int() {
            super("int", "智力", MIN_STAT, Short.MAX_VALUE);
        }
    }

    @CommandInfo(category = CommandCategory.CHARACTER, args = "<數值>", value = "設定自己的幸運。")
    public static class Luk extends SetStat {

        public Luk() {
            super("luk", "幸運", MIN_STAT, Short.MAX_VALUE);
        }
    }

    @CommandInfo(category = CommandCategory.CHARACTER, args = "<數值>", value = "設定自己的最大 HP，並補滿 HP。")
    public static class HP extends SetStat {

        public HP() {
            super("maxhp", "最大 HP ", 1, PlayerStats.MAX_HP);
        }
    }

    @CommandInfo(category = CommandCategory.CHARACTER, args = "<數值>", value = "設定自己的最大 MP，並補滿 MP。")
    public static class MP extends SetStat {

        public MP() {
            super("maxmp", "最大 MP ", 1, PlayerStats.MAX_MP);
        }
    }

    /** 四項能力值與 HP、MP 上限全滿，不改等級。 */
    @CommandInfo(category = CommandCategory.CHARACTER, value = "將自己的四項能力值和最大 HP、MP 全部加到上限，不改變等級。")
    public static class MaxStats extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            setAllStats(c, Short.MAX_VALUE, PlayerStats.MAX_HP, PlayerStats.MAX_MP);
            c.getPlayer().dropMessage(6, "能力值已全滿。");
            return 1;
        }
    }

    /** 四項能力值與 HP、MP 上限回到新角色的數值，不改等級，也不退回能力點數。 */
    @CommandInfo(category = CommandCategory.CHARACTER, value = "將自己的四項能力值和最大 HP、MP 還原為新角色的數值，不退回能力點數。")
    public static class MinStats extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            setAllStats(c, MIN_STAT, 50, 50);
            c.getPlayer().dropMessage(6, "能力值已還原為最低值。");
            return 1;
        }
    }

    private static void setAllStats(final MapleClient c, final int stat, final int maxHp, final int maxMp) {
        CharacterLiveEdit.apply(c.getPlayer(), Map.of("str", stat, "dex", stat, "int", stat, "luk", stat,
                "maxhp", maxHp, "maxmp", maxMp, "hp", PlayerStats.MAX_HP, "mp", PlayerStats.MAX_MP));
    }

    /** 對自己施放管理員技能：終極祈禱、終極祝福、hyper body、終極輕功。 */
    @CommandInfo(category = CommandCategory.CHARACTER, value = "對自己施放管理員的增益技能：終極祈禱、終極祝福、hyper body 和終極輕功。")
    public static class Buff extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            for (final int id : new int[]{9001002, 9001003, 9001008, 9001001}) {
                SkillFactory.getSkill(id).getEffect(1).applyTo(c.getPlayer());
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.CHARACTER, value = "取消自己身上的所有增益效果。")
    public static class CancelBuffs extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            c.getPlayer().cancelAllBuffs();
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.ITEM, args = "<數量>", value = "增加自己的楓幣，負數則減少。")
    public static class Mesos extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            final Integer amount = CommandProcessorUtil.getIntArg(c, splitted, 1, -Integer.MAX_VALUE, Integer.MAX_VALUE, "!mesos <數量>");
            if (amount == null) {
                return 0;
            }
            if (!c.getPlayer().gainMeso(amount, true)) {
                c.getPlayer().dropMessage(6, "楓幣不足或超過上限，沒有變動。");
                return 0;
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.ITEM, args = "<玩家> <數量>", value = "增加玩家的楓幣，負數則減少。")
    public static class GiveMeso extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            final Integer amount = CommandProcessorUtil.getIntArg(c, splitted, 2, -Integer.MAX_VALUE, Integer.MAX_VALUE, "!givemeso <玩家> <數量>");
            final MapleCharacter victim = amount == null ? null : CommandProcessorUtil.findPlayer(c, splitted[1]);
            if (victim == null) {
                return 0;
            }
            if (!victim.gainMeso(amount, true)) {
                c.getPlayer().dropMessage(6, victim.getName() + " 的楓幣不足或超過上限，沒有變動。");
                return 0;
            }
            c.getPlayer().dropMessage(6, victim.getName() + " 的楓幣已調整 " + amount + "，目前 " + victim.getMeso() + "。");
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.ITEM, args = "<玩家> <數量>", value = "增加玩家的 CASH 點數，負數則減少。")
    public static class 發點數 extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            final Integer amount = CommandProcessorUtil.getIntArg(c, splitted, 2, -Integer.MAX_VALUE, Integer.MAX_VALUE, "!發點數 <玩家> <數量>");
            final MapleCharacter victim = amount == null ? null : CommandProcessorUtil.findPlayer(c, splitted[1]);
            if (victim == null) {
                return 0;
            }
            if (!victim.modifyCSPoints(1, amount, true)) {
                c.getPlayer().dropMessage(6, victim.getName() + " 的點數不足或超過上限，沒有變動。");
                return 0;
            }
            c.getPlayer().dropMessage(6, victim.getName() + " 的點數已調整 " + amount + "，目前 " + victim.getCSPoints(1) + "。");
            return 1;
        }
    }

    /** 發點數給所有線上玩家，包含在購物商城和拍賣裡的。 */
    @CommandInfo(category = CommandCategory.ITEM, args = "<數量>", value = "增加所有線上玩家的 CASH 點數，包含在購物商城和拍賣裡的人，負數則減少。")
    public static class 全服發點數 extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            final Integer amount = CommandProcessorUtil.getIntArg(c, splitted, 1, -Integer.MAX_VALUE, Integer.MAX_VALUE, "!全服發點數 <數量>");
            if (amount == null) {
                return 0;
            }
            final List<MapleCharacter> players = new ArrayList<>();
            for (final ChannelServer cserv : ChannelServer.getAllInstances()) {
                players.addAll(cserv.getPlayerStorage().getAllCharacters());
            }
            // 商城裡的客戶端畫面不同，只改點數、不送訊息
            final List<MapleCharacter> shoppers = new ArrayList<>(CashShopServer.getPlayerStorage().getAllCharacters());
            shoppers.addAll(CashShopServer.getPlayerStorageMTS().getAllCharacters());

            int changed = 0;
            for (final MapleCharacter chr : players) {
                changed += chr.modifyCSPoints(1, amount, true) ? 1 : 0;
            }
            for (final MapleCharacter chr : shoppers) {
                changed += chr.modifyCSPoints(1, amount, false) ? 1 : 0;
            }
            final int refused = players.size() + shoppers.size() - changed;
            c.getPlayer().dropMessage(6, "已調整 " + changed + " 位玩家的點數"
                    + (refused > 0 ? "，" + refused + " 位因不足或超過上限沒有變動。" : "。"));
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.CHARACTER, args = "<髮型代碼>", value = "更換自己的髮型。")
    public static class Hair extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            return setStyle(c, splitted, "Hair", "髮型");
        }
    }

    @CommandInfo(category = CommandCategory.CHARACTER, args = "<臉型代碼>", value = "更換自己的臉型。")
    public static class Face extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            return setStyle(c, splitted, "Face", "臉型");
        }
    }

    private static int setStyle(final MapleClient c, final String[] splitted, final String type, final String label) {
        final Integer id = CommandProcessorUtil.getIntArg(c, splitted, 1, 0, Integer.MAX_VALUE, splitted[0] + " <" + label + "代碼>");
        if (id == null) {
            return 0;
        }
        if (!MapleItemInformationProvider.getInstance().styleExists(type, id)) {
            c.getPlayer().dropMessage(6, label + " " + id + " 不存在。");
            return 0;
        }
        CharacterLiveEdit.apply(c.getPlayer(), Map.of(type.toLowerCase(), id));
        c.getPlayer().dropMessage(6, label + "已改為 " + id + "。");
        return 1;
    }

    public static class Job extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            c.getPlayer().changeJob(Integer.parseInt(splitted[1]));
            return 1;
        }
    }

    public static class GainMeso extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            c.getPlayer().gainMeso(Integer.MAX_VALUE - c.getPlayer().getMeso(), true);
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.ITEM, args = "<數量>", value = "增加自己的 CASH 點數，負數則減少。")
    public static class GainCash extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (splitted.length < 2) {
                c.getPlayer().dropMessage(5, "需要數量參數.");
                return 0;
            }
            c.getPlayer().modifyCSPoints(1, Integer.parseInt(splitted[1]), true);
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.ITEM, args = "<數量>", value = "增加自己的楓葉點數，負數則減少。")
    public static class GainMP extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (splitted.length < 2) {
                c.getPlayer().dropMessage(5, "需要數量參數.");
                return 0;
            }
            c.getPlayer().modifyCSPoints(2, Integer.parseInt(splitted[1]), true);
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.ITEM, args = "<數量>", value = "增加自己的 points 點數，負數則減少。")
    public static class GainP extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (splitted.length < 2) {
                c.getPlayer().dropMessage(5, "需要數量參數.");
                return 0;
            }
            c.getPlayer().setPoints(c.getPlayer().getPoints() + Integer.parseInt(splitted[1]));
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.ITEM, args = "<數量>", value = "增加自己的 vpoints 點數，負數則減少。")
    public static class GainVP extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (splitted.length < 2) {
                c.getPlayer().dropMessage(5, "需要數量參數.");
                return 0;
            }
            c.getPlayer().setVPoints(c.getPlayer().getVPoints() + Integer.parseInt(splitted[1]));
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.CHARACTER, value = "讓自己升一級。")
    public static class LevelUp extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (c.getPlayer().getLevel() < MaxLevel.get()) {
                // 剛好補滿這一級，只升一級
                c.getPlayer().gainExp(GameConstants.getExpNeededForLevel(c.getPlayer().getLevel()) - c.getPlayer().getExp(), true, false, true);
            }
            return 1;
        }
    }

    public static class Level extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            c.getPlayer().setLevel((short) Math.clamp(Integer.parseInt(splitted[1]), 1, MaxLevel.get()));
            c.getPlayer().levelUp();
            // 原本等級的經驗值可能比新等級所需的還多，留著會在下一次獲得經驗時連升好幾級
            if (c.getPlayer().getExp() < 0 || c.getPlayer().getExp() >= GameConstants.getExpNeededForLevel(c.getPlayer().getLevel())) {
                c.getPlayer().gainExp(-c.getPlayer().getExp(), false, false, true);
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.QUERY, args = "<玩家>", value = "查看本頻道玩家的 points 點數。")
    public static class CheckPoint extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (splitted.length < 2) {
                c.getPlayer().dropMessage(6, "!checkpoint <player name>.");
                return 0;
            }
            MapleCharacter chrs = c.getChannelServer().getPlayerStorage().getCharacterByName(splitted[1]);
            if (chrs == null) {
                c.getPlayer().dropMessage(6, "請確認有在正確的頻道");
            } else {
                c.getPlayer().dropMessage(6, chrs.getName() + " 有 " + chrs.getPoints() + " 點數.");
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.ITEM, args = "<玩家> <數量>", value = "增加本頻道玩家的 points 點數，負數則減少。")
    public static class GivePoint extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (splitted.length < 3) {
                c.getPlayer().dropMessage(6, "!givepoint <player> <amount>.");
                return 0;
            }
            MapleCharacter chrs = c.getChannelServer().getPlayerStorage().getCharacterByName(splitted[1]);
            if (chrs == null) {
                c.getPlayer().dropMessage(6, "請確認有在正確的頻道");
            } else {
                chrs.setPoints(chrs.getPoints() + Integer.parseInt(splitted[2]));
                c.getPlayer().dropMessage(6, "在您給了" + splitted[1] +" " + splitted[2]  + "點了之後 共擁有 " + chrs.getPoints() + " 點");
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.QUERY, args = "<玩家>", value = "查看本頻道玩家的 vpoints 點數。")
    public static class CheckVPoint extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (splitted.length < 2) {
                c.getPlayer().dropMessage(6, "!checkVpoint <player>");
                return 0;
            }
            MapleCharacter chrs = c.getChannelServer().getPlayerStorage().getCharacterByName(splitted[1]);
            if (chrs == null) {
                c.getPlayer().dropMessage(6, "Make sure they are in the correct channel");
            } else {
                c.getPlayer().dropMessage(6, chrs.getName() + " has " + chrs.getVPoints() + " vpoints.");
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.ITEM, args = "<玩家> <數量>", value = "增加本頻道玩家的 vpoints 點數，負數則減少。")
    public static class GiveVPoint extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (splitted.length < 3) {
                c.getPlayer().dropMessage(6, "!givevpoint <player> <amount>");
                return 0;
            }
            MapleCharacter chrs = c.getChannelServer().getPlayerStorage().getCharacterByName(splitted[1]);
            if (chrs == null) {
                c.getPlayer().dropMessage(6, "Make sure they are in the correct channel");
            } else {
                chrs.setVPoints(chrs.getVPoints() + Integer.parseInt(splitted[2]));
                c.getPlayer().dropMessage(6, splitted[1] + " has " + chrs.getVPoints() + " vpoints, after giving " + splitted[2] + ".");
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.PLAYER, args = "<狀態> [玩家] <等級>", value = "對玩家施加異常狀態，不填玩家時對整張地圖的人施加。狀態可以是 SEAL、DARKNESS、WEAKEN、STUN、CURSE、POISON、SLOW、SEDUCE、REVERSE、ZOMBIFY、POTION、SHADOW、BLIND 或 FREEZE。")
    public static class Disease extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (splitted.length < 3) {
                c.getPlayer().dropMessage(6, "!disease <type> [charname] <level> where type = SEAL/DARKNESS/WEAKEN/STUN/CURSE/POISON/SLOW/SEDUCE/REVERSE/ZOMBIFY/POTION/SHADOW/BLIND/FREEZE");
                return 0;
            }
            int type = 0;
            MapleDisease dis = null;
            if (splitted[1].equalsIgnoreCase("SEAL")) {
                type = 120;
            } else if (splitted[1].equalsIgnoreCase("DARKNESS")) {
                type = 121;
            } else if (splitted[1].equalsIgnoreCase("WEAKEN")) {
                type = 122;
            } else if (splitted[1].equalsIgnoreCase("STUN")) {
                type = 123;
            } else if (splitted[1].equalsIgnoreCase("CURSE")) {
                type = 124;
            } else if (splitted[1].equalsIgnoreCase("POISON")) {
                type = 125;
            } else if (splitted[1].equalsIgnoreCase("SLOW")) {
                type = 126;
            } else if (splitted[1].equalsIgnoreCase("SEDUCE")) {
                type = 128;
            } else if (splitted[1].equalsIgnoreCase("REVERSE")) {
                type = 132;
            } else if (splitted[1].equalsIgnoreCase("ZOMBIFY")) {
                type = 133;
            } else if (splitted[1].equalsIgnoreCase("POTION")) {
                type = 134;
            } else if (splitted[1].equalsIgnoreCase("SHADOW")) {
                type = 135;
            } else if (splitted[1].equalsIgnoreCase("BLIND")) {
                type = 136;
            } else if (splitted[1].equalsIgnoreCase("FREEZE")) {
                type = 137;
            } else {
                c.getPlayer().dropMessage(6, "!disease <type> [charname] <level> where type = SEAL/DARKNESS/WEAKEN/STUN/CURSE/POISON/SLOW/SEDUCE/REVERSE/ZOMBIFY/POTION/SHADOW/BLIND/FREEZE");
                return 0;
            }
            dis = MapleDisease.getBySkill(type);
            if (splitted.length == 4) {
                MapleCharacter victim = c.getChannelServer().getPlayerStorage().getCharacterByName(splitted[2]);
                if (victim == null) {
                    c.getPlayer().dropMessage(5, "Not found.");
                    return 0;
                }
                victim.setChair(0);
                victim.getClient().send(CharacterPacket.cancelChair(-1));
                victim.getMap().broadcastMessage(victim, CharacterPacket.showChair(c.getPlayer().getId(), 0), false);
                victim.giveDebuff(dis, MobSkillFactory.getMobSkill(type, CommandProcessorUtil.getOptionalIntArg(splitted, 3, 1)));
            } else {
                for (MapleCharacter victim : c.getPlayer().getMap().getCharactersThreadsafe()) {
                    victim.setChair(0);
                    victim.getClient().send(CharacterPacket.cancelChair(-1));
                    victim.getMap().broadcastMessage(victim, CharacterPacket.showChair(c.getPlayer().getId(), 0), false);
                    victim.giveDebuff(dis, MobSkillFactory.getMobSkill(type, CommandProcessorUtil.getOptionalIntArg(splitted, 2, 1)));
                }
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.ITEM, args = "<數量>", value = "增加所有頻道玩家的楓幣，負數則減少。")
    public static class MesoEveryone extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            for (ChannelServer cserv : ChannelServer.getAllInstances()) {
                for (MapleCharacter mch : cserv.getPlayerStorage().getAllCharacters()) {
                    mch.gainMeso(Integer.parseInt(splitted[1]), true);
                }
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.CHARACTER, value = "產生一個自己的分身。")
    public static class CloneMe extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            c.getPlayer().cloneLook();
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.CHARACTER, value = "移除自己的所有分身。")
    public static class DisposeClones extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            c.getPlayer().dropMessage(6, c.getPlayer().getCloneSize() + " clones disposed.");
            c.getPlayer().disposeClones();
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.QUERY, args = "<玩家>", value = "顯示本頻道玩家的詳細狀態，包含 HP、MP、攻擊力、能力值、經驗值、延遲和 IP。")
    public static class CharInfo extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            final StringBuilder builder = new StringBuilder();
            final MapleCharacter other = c.getChannelServer().getPlayerStorage().getCharacterByName(splitted[1]);
            if (other == null) {
                builder.append("...does not exist");
                c.getPlayer().dropMessage(6, builder.toString());
                return 0;
            }
            if (other.getClient().getLastPing() <= 0) {
                other.getClient().sendPing();
            }
            builder.append(MapleClient.getLogMessage(other, ""));
            builder.append(" at ").append(other.getPosition().x);
            builder.append(" /").append(other.getPosition().y);

            builder.append(" || HP : ");
            builder.append(other.getStat().getHp());
            builder.append(" /");
            builder.append(other.getStat().getCurrentMaxHp());

            builder.append(" || MP : ");
            builder.append(other.getStat().getMp());
            builder.append(" /");
            builder.append(other.getStat().getCurrentMaxMp());

            builder.append(" || WATK : ");
            builder.append(other.getStat().getTotalWatk());
            builder.append(" || MATK : ");
            builder.append(other.getStat().getTotalMagic());
            builder.append(" || MAXDAMAGE : ");
            builder.append(other.getStat().getCurrentMaxBaseDamage());
            builder.append(" || DAMAGE% : ");
            builder.append(other.getStat().dam_r);
            builder.append(" || BOSSDAMAGE% : ");
            builder.append(other.getStat().bossdam_r);

            builder.append(" || STR : ");
            builder.append(other.getStat().getStr());
            builder.append(" || DEX : ");
            builder.append(other.getStat().getDex());
            builder.append(" || INT : ");
            builder.append(other.getStat().getInt());
            builder.append(" || LUK : ");
            builder.append(other.getStat().getLuk());

            builder.append(" || Total STR : ");
            builder.append(other.getStat().getTotalStr());
            builder.append(" || Total DEX : ");
            builder.append(other.getStat().getTotalDex());
            builder.append(" || Total INT : ");
            builder.append(other.getStat().getTotalInt());
            builder.append(" || Total LUK : ");
            builder.append(other.getStat().getTotalLuk());

            builder.append(" || EXP : ");
            builder.append(other.getExp());

            builder.append(" || hasParty : ");
            builder.append(other.getParty() != null);

            builder.append(" || hasTrade: ");
            builder.append(other.getTrade() != null);
            builder.append(" || Latency: ");
            builder.append(other.getClient().getLatency());
            builder.append(" || PING: ");
            builder.append(other.getClient().getLastPing());
            builder.append(" || PONG: ");
            builder.append(other.getClient().getLastPong());
            builder.append(" || remoteAddress: ");

            other.getClient().debugMessage(builder);

            c.getPlayer().dropMessage(6, builder.toString());
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.QUEST, args = "<任務代碼>", value = "放棄自己進行中的任務。")
    public static class ResetQuest extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            MapleQuest.getInstance(Integer.parseInt(splitted[1])).forfeit(c.getPlayer());
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.QUEST, args = "<任務代碼> <NPC 代碼>", value = "讓自己接受任務，需要符合任務條件。")
    public static class StartQuest extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            MapleQuest.getInstance(Integer.parseInt(splitted[1])).start(c.getPlayer(), Integer.parseInt(splitted[2]));
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.QUEST, args = "<任務代碼> <NPC 代碼> <獎勵選項>", value = "讓自己完成任務並取得獎勵，需要符合任務條件。")
    public static class CompleteQuest extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            MapleQuest.getInstance(Integer.parseInt(splitted[1])).complete(c.getPlayer(), Integer.parseInt(splitted[2]), Integer.parseInt(splitted[3]));
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.QUEST, args = "<任務代碼> <NPC 代碼> [自訂資料]", value = "讓自己強制接受任務，不檢查條件。")
    public static class FStartQuest extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            MapleQuest.getInstance(Integer.parseInt(splitted[1])).forceStart(c.getPlayer(), Integer.parseInt(splitted[2]), splitted.length >= 4 ? splitted[3] : null);
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.QUEST, args = "<任務代碼> <NPC 代碼>", value = "讓自己強制完成任務，不檢查條件，也不會取得獎勵。")
    public static class FCompleteQuest extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            MapleQuest.getInstance(Integer.parseInt(splitted[1])).forceComplete(c.getPlayer(), Integer.parseInt(splitted[2]));
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.QUEST, args = "<玩家> <任務代碼> <NPC 代碼> [自訂資料]", value = "讓本頻道的玩家強制接受任務，不檢查條件。")
    public static class FStartOther extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            MapleQuest.getInstance(Integer.parseInt(splitted[2])).forceStart(c.getChannelServer().getPlayerStorage().getCharacterByName(splitted[1]), Integer.parseInt(splitted[3]), splitted.length > 4 ? splitted[4] : null);
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.QUEST, args = "<玩家> <任務代碼> <NPC 代碼>", value = "讓本頻道的玩家強制完成任務，不檢查條件，也不會取得獎勵。")
    public static class FCompleteOther extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            MapleQuest.getInstance(Integer.parseInt(splitted[2])).forceComplete(c.getChannelServer().getPlayerStorage().getCharacterByName(splitted[1]), Integer.parseInt(splitted[3]));
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.CHARACTER, value = "重新載入自己的角色和目前地圖，效果類似重新登入。")
    public static class FakeRelog extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            MapleCharacter player = c.getPlayer();
            c.send(CharacterPacket.getCharInfo(player));
            player.getMap().removePlayer(player);
            player.getMap().addPlayer(player);
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.PLAYER, args = "<m/c/w>", value = "將 GM 以外的玩家全部踢下線。m 是目前地圖，c 是目前頻道，w 是所有頻道。")
    public static class DCAll extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            int range = -1;
            if (splitted[1].equals("m")) {
                range = 0;
            } else if (splitted[1].equals("c")) {
                range = 1;
            } else if (splitted[1].equals("w")) {
                range = 2;
            }
            if (range == -1) {
                range = 1;
            }
            if (range == 0) {
                c.getPlayer().getMap().disconnectAll();
            } else if (range == 1) {
                c.getChannelServer().getPlayerStorage().disconnectAll(true);
            } else if (range == 2) {
                for (ChannelServer cserv : ChannelServer.getAllInstances()) {
                    cserv.getPlayerStorage().disconnectAll(true);
                }
            }
            return 1;
        }
    }
}
