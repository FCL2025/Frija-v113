package client.messages.commands;

import constants.MapConstants;
import constants.ServerConstants.PlayerGMRank;
import client.MapleCharacter;
import client.MapleClient;
import client.MapleStat;
import client.PlayerStats;
import client.inventory.IItem;
import client.inventory.ItemFlag;
import client.inventory.MapleInventory;
import client.inventory.MapleInventoryType;
import client.inventory.MaplePet;
import client.messages.CommandProcessorUtil;
import scripting.NPCScriptManager;
import server.life.MapleMonster;
import server.maps.MapleMapObject;
import server.maps.MapleMapObjectType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import server.MapleInventoryManipulator;
import tools.Pair;
import tools.StringUtil;
import handling.world.Broadcast;
import tools.FileoutputUtil;
import tools.packet.CharacterPacket;
import tools.packet.ChatPacket;


/**
 *
 * @author Emilyx3
 */
public class PlayerCommand {

    private static final System.Logger LOG = System.getLogger(PlayerCommand.class.getName());

    public static PlayerGMRank getPlayerLevelRequired() {
        return PlayerGMRank.NORMAL;
    }

    public abstract static class OpenNPCCommand extends CommandExecute {

        protected int npc = -1;
        private static int[] npcs = { //Ish yur job to make sure these are in order and correct ;(
            9010017,};

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (npc != 1 && c.getPlayer().getMapId() != 910000000) { //drpcash can use anywhere
                for (int i : MapConstants.blockedMaps) {
                    if (c.getPlayer().getMapId() == i) {
                        c.getPlayer().dropMessage(1, "你不能在這裡使用指令.");
                        return 0;
                    }
                }
                if (c.getPlayer().getLevel() < 10) {
                    c.getPlayer().dropMessage(1, "你的等級必須是10等.");
                    return 0;
                }
                if (c.getPlayer().getMap().getSquadByMap() != null || c.getPlayer().getEventInstance() != null || c.getPlayer().getMap().getEMByMap() != null || c.getPlayer().getMapId() >= 990000000/* || FieldLimitType.VipRock.check(c.getPlayer().getMap().getFieldLimit())*/) {
                    c.getPlayer().dropMessage(1, "你不能在這裡使用指令.");
                    return 0;
                }
                if ((c.getPlayer().getMapId() >= 680000210 && c.getPlayer().getMapId() <= 680000502) || (c.getPlayer().getMapId() / 1000 == 980000 && c.getPlayer().getMapId() != 980000000) || (c.getPlayer().getMapId() / 100 == 1030008) || (c.getPlayer().getMapId() / 100 == 922010) || (c.getPlayer().getMapId() / 10 == 13003000)) {
                    c.getPlayer().dropMessage(1, "你不能在這裡使用指令.");
                    return 0;
                }
            }
            NPCScriptManager.getInstance().start(c, npcs[npc]);
            return 1;
        }
    }
    public static class DropCash extends 丟裝 {
    }
    public static class 丟裝 extends OpenNPCCommand {

        public 丟裝() {
            npc = 0;
        }
    }
    public static class ea extends 查看 {
    }
    public static class 解卡 extends 查看 {
    }
        public static class 查看 extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            NPCScriptManager.getInstance().dispose(c);
            c.send(CharacterPacket.enableActions());
            c.getPlayer().dropMessage(1, "解卡完畢.");
            c.getPlayer().dropMessage(6, "當前時間是" + FileoutputUtil.currentReadable_Time() + " GMT+8 | 經驗值倍率 " + (Math.round(c.getPlayer().getEXPMod()) * 100) * Math.round(c.getPlayer().getStat().expBuff / 100.0) + "%, 掉寶倍率 " + (Math.round(c.getPlayer().getDropMod()) * 100) * Math.round(c.getPlayer().getStat().dropBuff / 100.0) + "%, 楓幣倍率 " + Math.round(c.getPlayer().getStat().mesoBuff / 100.0) * 100 + "%");
            c.getPlayer().dropMessage(6, "當前延遲 " + c.getPlayer().getClient().getLatency() + " 毫秒");
            return 1;
        }
    }
        

            public static class mob extends 怪物 {
    }
        public static class 怪物 extends CommandExecute {
        @Override
        public int execute(MapleClient c, String[] splitted) {
            MapleMonster mob = null;
            for (final MapleMapObject monstermo : c.getPlayer().getMap().getMapObjectsInRange(c.getPlayer().getPosition(), 100000, Arrays.asList(MapleMapObjectType.MONSTER))) {
                mob = (MapleMonster) monstermo;
                if (mob.isAlive()) {
                    c.getPlayer().dropMessage(6, "怪物 " + mob.toString());
                    break; //only one
                }
            }
            if (mob == null) {
                c.getPlayer().dropMessage(6, "找不到地圖上的怪物");
            }
            return 1;
        }
    }

    /** 快速配點，上限和伺服器處理加點按鈕時一樣。 */
    public abstract static class DistributeStat extends CommandExecute {

        private final MapleStat stat;
        private final String label;

        DistributeStat(final MapleStat stat, final String label) {
            this.stat = stat;
            this.label = label;
        }

        @Override
        public int execute(MapleClient c, String[] splitted) {
            final Integer amount = CommandProcessorUtil.getIntArg(c, splitted, 1, 1, PlayerStats.MAX_STAT, splitted[0] + " <數量>");
            if (amount == null) {
                return 0;
            }
            final MapleCharacter chr = c.getPlayer();
            final PlayerStats stats = chr.getStat();
            if (chr.getRemainingAp() < amount) {
                chr.dropMessage(6, "能力點數不足，剩下 " + chr.getRemainingAp() + " 點。");
                return 0;
            }
            final int current = switch (stat) {
                case STR -> stats.getStr();
                case DEX -> stats.getDex();
                case INT -> stats.getInt();
                default -> stats.getLuk();
            };
            final int value = current + amount;
            if (value > PlayerStats.MAX_STAT) {
                chr.dropMessage(6, label + "最高只能到 " + PlayerStats.MAX_STAT + "，目前是 " + current + "。");
                return 0;
            }
            switch (stat) {
                case STR -> stats.setStr((short) value);
                case DEX -> stats.setDex((short) value);
                case INT -> stats.setInt((short) value);
                default -> stats.setLuk((short) value);
            }
            chr.setRemainingAp((short) (chr.getRemainingAp() - amount));
            final List<Pair<MapleStat, Integer>> update = new ArrayList<>(2);
            update.add(new Pair<>(stat, value));
            update.add(new Pair<>(MapleStat.AVAILABLEAP, (int) chr.getRemainingAp()));
            c.send(CharacterPacket.updatePlayerStats(update, chr.getJob()));
            chr.dropMessage(6, label + "增加 " + amount + "，剩下 " + chr.getRemainingAp() + " 點。");
            return 1;
        }
    }

    public static class STR extends DistributeStat {

        public STR() {
            super(MapleStat.STR, "力量");
        }
    }

    public static class DEX extends DistributeStat {

        public DEX() {
            super(MapleStat.DEX, "敏捷");
        }
    }

    public static class INT extends DistributeStat {

        public INT() {
            super(MapleStat.INT, "智力");
        }
    }

    public static class LUK extends DistributeStat {

        public LUK() {
            super(MapleStat.LUK, "幸運");
        }
    }

    /** 刪除背包一段欄位的道具，無法復原。上鎖的道具會保留。 */
    public static class 清除道具 extends CommandExecute {

        private static final String USAGE = "@清除道具 <裝備/消耗/裝飾/其他/特殊> <開始格> <結束格>";

        @Override
        public int execute(MapleClient c, String[] splitted) {
            final MapleCharacter chr = c.getPlayer();
            final MapleInventoryType type = splitted.length < 4 ? null : switch (splitted[1]) {
                case "裝備" -> MapleInventoryType.EQUIP;
                case "消耗" -> MapleInventoryType.USE;
                case "裝飾" -> MapleInventoryType.SETUP;
                case "其他" -> MapleInventoryType.ETC;
                case "特殊" -> MapleInventoryType.CASH;
                default -> null;
            };
            if (type == null) {
                chr.dropMessage(6, "用法：" + USAGE);
                return 0;
            }
            final MapleInventory inventory = chr.getInventory(type);
            final int slots = inventory.getSlotLimit();
            final Integer start = CommandProcessorUtil.getIntArg(c, splitted, 2, 1, slots, USAGE);
            final Integer end = start == null ? null : CommandProcessorUtil.getIntArg(c, splitted, 3, start, slots, USAGE);
            if (end == null) {
                return 0;
            }
            if (!chr.isAlive() || chr.getTrade() != null || chr.getPlayerShop() != null || chr.getConversation() != 0) {
                chr.dropMessage(6, "死亡、交易、擺攤或和 NPC 對話時不能清除道具。");
                return 0;
            }
            if (type == MapleInventoryType.CASH) {
                for (final MaplePet pet : chr.getPets()) {
                    if (pet != null && pet.getSummoned()) {
                        chr.dropMessage(6, "請先收起寵物。");
                        return 0;
                    }
                }
            }
            final StringBuilder removed = new StringBuilder();
            int count = 0;
            int locked = 0;
            for (int slot = start; slot <= end; slot++) {
                final IItem item = inventory.getItem((short) slot);
                if (item == null) {
                    continue;
                }
                if (ItemFlag.LOCK.check(item.getFlag())) {
                    locked++;
                    continue;
                }
                removed.append(' ').append(item.getItemId()).append('x').append(item.getQuantity());
                MapleInventoryManipulator.removeFromSlot(c, type, (short) slot, item.getQuantity(), false);
                count++;
            }
            if (count > 0) {
                LOG.log(System.Logger.Level.INFO, chr.getName() + " 清除道具（" + splitted[1] + "）：" + removed);
            }
            chr.dropMessage(6, "已清除 " + count + " 格道具" + (locked > 0 ? "，保留 " + locked + " 格上鎖的道具。" : "。"));
            return 1;
        }
    }

    public static class CGM extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (splitted[1].length() == 0) {
                c.getPlayer().dropMessage(6, "請輸入訊息.");
                return 1;
            }
            if (c.getPlayer().isGM()){
                c.getPlayer().dropMessage(6, "因為你自己是GM所法使用此指令,可以嘗試!cngm <訊息> 來建立GM聊天頻道~");
                return 1;
            }
            if (!c.getPlayer().getCheatTracker().gmSpam(100000, 1)) { // 5 minutes.
                Broadcast.broadcastGMMessage(ChatPacket.serverNotice(6, "頻道 " + c.getPlayer().getClient().getChannel() + " 玩家 [" + c.getPlayer().getName()+ "] : " + StringUtil.joinStringFrom(splitted, 1)).getBytes());
                c.getPlayer().dropMessage(6, "訊息已經寄送給GM了!");
            } else {
                c.getPlayer().dropMessage(6, "為了防止對GM刷屏所以每1分鐘只能發一次.");
            }
            return 1;
        }
    }
        
            public static class help extends 幫助 {
    }
    public static class 幫助 extends CommandExecute {

        public int execute(MapleClient c, String[] splitted) {
            c.getPlayer().dropMessage(5, "指令列表 :");
            c.getPlayer().dropMessage(5, "@解卡/@ea/@查看 <解除異常+查看當前狀態>");
            c.getPlayer().dropMessage(5, "@丟裝/@DropCash <丟棄點裝>");
            c.getPlayer().dropMessage(5, "@怪物/@mob <查看身邊怪物訊息>");      
            c.getPlayer().dropMessage(5, "@str/@dex/@int/@luk 數量 <快速配點>");
            c.getPlayer().dropMessage(5, "@清除道具 欄位 開始格 結束格 <刪除背包道具，無法復原>");
            c.getPlayer().dropMessage(5, "@CGM 訊息 <傳送訊息給GM>");

            
            return 1;
        }
    }
}
