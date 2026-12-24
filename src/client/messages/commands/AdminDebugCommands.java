package client.messages.commands;

import client.MapleCharacter;
import constants.ServerConstants.PlayerGMRank;
import client.MapleClient;
import client.anticheat.CheatingOffense;
import database.DatabaseConnection;
import handling.channel.ChannelServer;
import handling.world.World;
import handling.world.CheaterData;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import provider.MapleData;
import provider.MapleDataProvider;
import provider.MapleDataProviderFactory;
import provider.MapleDataTool;
import scripting.NPCScriptManager;
import server.MapleItemInformationProvider;
import server.Timer;
import tools.CPUSampler;
import tools.Encodings;
import tools.Pair;
import tools.StringUtil;
import tools.packet.PlayerShopPacket;
import tools.packet.ServerPacket;

/**
 * ADMIN 指令：除錯、封包、效能取樣、測試與伺服器層級的資訊查詢。由 AdminCommand 拆出。
 *
 * @author Emilyx3
 */
public class AdminDebugCommands {

    private static final System.Logger LOG = System.getLogger(AdminDebugCommands.class.getName());

    public static PlayerGMRank getPlayerLevelRequired() {
        return PlayerGMRank.ADMIN;
    }

    public static class Online extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            c.getPlayer().dropMessage(6, "Characters connected to channel " + c.getChannel() + ":");
            c.getPlayer().dropMessage(6, c.getChannelServer().getPlayerStorage().getOnlinePlayers(true));
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.DEBUG, args = "<SQL 指令>", value = "直接在資料庫執行 SQL 指令，只能用於修改資料，不會顯示查詢結果。無法復原，請小心使用。")
    public static class SQL extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            try (Connection con = DatabaseConnection.getConnection();
                    PreparedStatement ps = con.prepareStatement(StringUtil.joinStringFrom(splitted, 1))) {
                ps.executeUpdate();
            } catch (SQLException e) {
                c.getPlayer().dropMessage(6, "An error occurred : " + e.getMessage());
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.PLAYER, args = "<玩家>", value = "開始或停止記錄本頻道玩家送出的封包，內容寫入 Logs/MonitorLogs。")
    public static class Monitor extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            MapleCharacter target = c.getChannelServer().getPlayerStorage().getCharacterByName(splitted[1]);
            if (target != null) {
                if (target.getClient().isMonitored()) {
                    target.getClient().setMonitored(false);
                    c.getPlayer().dropMessage(5, "Not monitoring " + target.getName() + " anymore.");
                } else {
                    target.getClient().setMonitored(true);
                    c.getPlayer().dropMessage(5, "Monitoring " + target.getName() + ".");
                }
            } else {
                c.getPlayer().dropMessage(5, "Target not found on channel.");
                return 0;
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.QUERY, value = "列出被外掛偵測記錄到的玩家和次數。")
    public static class Cheaters extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            List<CheaterData> cheaters = World.getCheaters();
            for (int x = cheaters.size() - 1; x >= 0; x--) {
                CheaterData cheater = cheaters.get(x);
                c.getPlayer().dropMessage(6, cheater.getInfo());
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.QUERY, value = "顯示各頻道和全伺服器的連線人數。")
    public static class Connected extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            java.util.Map<Integer, Integer> connected = World.getConnected();
            StringBuilder conStr = new StringBuilder("Connected Clients: ");
            boolean first = true;
            for (int i : connected.keySet()) {
                if (!first) {
                    conStr.append(", ");
                } else {
                    first = false;
                }
                if (i == 0) {
                    conStr.append("Total: ");
                    conStr.append(connected.get(i));
                } else {
                    conStr.append("Channel");
                    conStr.append(i);
                    conStr.append(": ");
                    conStr.append(connected.get(i));
                }
            }
            c.getPlayer().dropMessage(6, conStr.toString());
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.DEBUG, args = "[關鍵字]", value = "列出伺服器的執行緒，可以用關鍵字篩選。")
    public static class Threads extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            Thread[] threads = new Thread[Thread.activeCount()];
            Thread.enumerate(threads);
            String filter = "";
            if (splitted.length > 1) {
                filter = splitted[1];
            }
            for (int i = 0; i < threads.length; i++) {
                String tstring = threads[i].toString();
                if (tstring.toLowerCase().indexOf(filter.toLowerCase()) > -1) {
                    c.getPlayer().dropMessage(6, i + ": " + tstring);
                }
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.DEBUG, args = "<執行緒編號>", value = "顯示執行緒的堆疊。編號可以用 !threads 查詢。")
    public static class ShowTrace extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (splitted.length < 2) {
                throw new IllegalArgumentException();
            }
            Thread[] threads = new Thread[Thread.activeCount()];
            Thread.enumerate(threads);
            Thread t = threads[Integer.parseInt(splitted[1])];
            c.getPlayer().dropMessage(6, t.toString() + ":");
            for (StackTraceElement elem : t.getStackTrace()) {
                c.getPlayer().dropMessage(6, elem.toString());
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.DEBUG, args = "<偵測項目>", value = "開啟或關閉一項外掛偵測，例如 FASTATTACK。")
    public static class ToggleOffense extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            try {
                CheatingOffense co = CheatingOffense.valueOf(splitted[1]);
                co.setEnabled(!co.isEnabled());
            } catch (IllegalArgumentException iae) {
                c.getPlayer().dropMessage(6, "Offense " + splitted[1] + " not found");
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.QUERY, value = "顯示伺服器已經運作多久。")
    public static class Uptime extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            c.getPlayer().dropMessage(6, "Server has been up for " + StringUtil.getReadableMillis(ChannelServer.serverStartTime, System.currentTimeMillis()));
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.QUERY, args = "<npc/mob/item/map/skill> <名稱>", value = "用名稱查詢 NPC、怪物、道具、地圖或技能的代碼。")
    public static class Find extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (splitted.length == 1) {
                c.getPlayer().dropMessage(6, splitted[0] + ": <NPC> <MOB> <ITEM> <MAP> <SKILL>");
            } else if (splitted.length == 2) {
                c.getPlayer().dropMessage(6, "Provide something to search.");
            } else {
                String type = splitted[1];
                String search = StringUtil.joinStringFrom(splitted, 2);
                MapleData data = null;
                MapleDataProvider dataProvider = MapleDataProviderFactory.getDataProvider(new File(System.getProperty("net.sf.odinms.wzpath") + "/" + "String.wz"));
                c.getPlayer().dropMessage(6, "<<Type: " + type + " | Search: " + search + ">>");

                if (type.equalsIgnoreCase("NPC")) {
                    List<String> retNpcs = new ArrayList<>();
                    data = dataProvider.getData("Npc.img");
                    List<Pair<Integer, String>> npcPairList = new LinkedList<>();
                    for (MapleData npcIdData : data.getChildren()) {
                        npcPairList.add(new Pair<>(Integer.parseInt(npcIdData.getName()), MapleDataTool.getString(npcIdData.getChildByPath("name"), "NO-NAME")));
                    }
                    for (Pair<Integer, String> npcPair : npcPairList) {
                        if (npcPair.getRight().toLowerCase().contains(search.toLowerCase())) {
                            retNpcs.add(npcPair.getLeft() + " - " + npcPair.getRight());
                        }
                    }
                    if (retNpcs != null && retNpcs.size() > 0) {
                        for (String singleRetNpc : retNpcs) {
                            c.getPlayer().dropMessage(6, singleRetNpc);
                        }
                    } else {
                        c.getPlayer().dropMessage(6, "No NPC's Found");
                    }

                } else if (type.equalsIgnoreCase("MAP")) {
                    List<String> retMaps = new ArrayList<>();
                    data = dataProvider.getData("Map.img");
                    List<Pair<Integer, String>> mapPairList = new LinkedList<>();
                    for (MapleData mapAreaData : data.getChildren()) {
                        for (MapleData mapIdData : mapAreaData.getChildren()) {
                            mapPairList.add(new Pair<>(Integer.parseInt(mapIdData.getName()), MapleDataTool.getString(mapIdData.getChildByPath("streetName"), "NO-NAME") + " - " + MapleDataTool.getString(mapIdData.getChildByPath("mapName"), "NO-NAME")));
                        }
                    }
                    for (Pair<Integer, String> mapPair : mapPairList) {
                        if (mapPair.getRight().toLowerCase().contains(search.toLowerCase())) {
                            retMaps.add(mapPair.getLeft() + " - " + mapPair.getRight());
                        }
                    }
                    if (retMaps != null && retMaps.size() > 0) {
                        for (String singleRetMap : retMaps) {
                            c.getPlayer().dropMessage(6, singleRetMap);
                        }
                    } else {
                        c.getPlayer().dropMessage(6, "No Maps Found");
                    }
                } else if (type.equalsIgnoreCase("MOB")) {
                    List<String> retMobs = new ArrayList<>();
                    data = dataProvider.getData("Mob.img");
                    List<Pair<Integer, String>> mobPairList = new LinkedList<>();
                    for (MapleData mobIdData : data.getChildren()) {
                        mobPairList.add(new Pair<>(Integer.parseInt(mobIdData.getName()), MapleDataTool.getString(mobIdData.getChildByPath("name"), "NO-NAME")));
                    }
                    for (Pair<Integer, String> mobPair : mobPairList) {
                        if (mobPair.getRight().toLowerCase().contains(search.toLowerCase())) {
                            retMobs.add(mobPair.getLeft() + " - " + mobPair.getRight());
                        }
                    }
                    if (retMobs != null && retMobs.size() > 0) {
                        for (String singleRetMob : retMobs) {
                            c.getPlayer().dropMessage(6, singleRetMob);
                        }
                    } else {
                        c.getPlayer().dropMessage(6, "No Mob's Found");
                    }

                } else if (type.equalsIgnoreCase("ITEM")) {
                    List<String> retItems = new ArrayList<>();
                    for (Pair<Integer, String> itemPair : MapleItemInformationProvider.getInstance().getAllItems()) {
                        if (itemPair.getRight().toLowerCase().contains(search.toLowerCase())) {
                            retItems.add(itemPair.getLeft() + " - " + itemPair.getRight());
                        }
                    }
                    if (retItems != null && retItems.size() > 0) {
                        for (String singleRetItem : retItems) {
                            c.getPlayer().dropMessage(6, singleRetItem);
                        }
                    } else {
                        c.getPlayer().dropMessage(6, "No Item's Found");
                    }

                } else if (type.equalsIgnoreCase("SKILL")) {
                    List<String> retSkills = new ArrayList<>();
                    data = dataProvider.getData("Skill.img");
                    List<Pair<Integer, String>> skillPairList = new LinkedList<>();
                    for (MapleData skillIdData : data.getChildren()) {
                        skillPairList.add(new Pair<>(Integer.parseInt(skillIdData.getName()), MapleDataTool.getString(skillIdData.getChildByPath("name"), "NO-NAME")));
                    }
                    for (Pair<Integer, String> skillPair : skillPairList) {
                        if (skillPair.getRight().toLowerCase().contains(search.toLowerCase())) {
                            retSkills.add(skillPair.getLeft() + " - " + skillPair.getRight());
                        }
                    }
                    if (retSkills != null && retSkills.size() > 0) {
                        for (String singleRetSkill : retSkills) {
                            c.getPlayer().dropMessage(6, singleRetSkill);
                        }
                    } else {
                        c.getPlayer().dropMessage(6, "No Skills Found");
                    }
                } else {
                    c.getPlayer().dropMessage(6, "Sorry, that search call is unavailable");
                }
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.QUERY, args = "<npc/mob/item/map/skill> <名稱>", value = "用途和 !find 相同。")
    public static class ID extends Find {
    }

    @CommandInfo(category = CommandCategory.QUERY, args = "<npc/mob/item/map/skill> <名稱>", value = "用途和 !find 相同。")
    public static class LookUp extends Find {
    }

    @CommandInfo(category = CommandCategory.QUERY, args = "<npc/mob/item/map/skill> <名稱>", value = "用途和 !find 相同。")
    public static class Search extends Find {
    }

    /**
     * 開啟檢索工具（npc/AdvancedSearch.js）找道具、地圖、怪物或 NPC：!sea [item|map|mob|npc] [名稱或 ID]。
     */
    @CommandInfo(category = CommandCategory.QUERY, args = "[item/map/mob/npc] [名稱或代碼]", value = "開啟檢索工具，點選結果就能取得道具、傳送到地圖、在自己的位置召喚怪物（一次最多 500 隻）或新增 NPC。NPC 只出現在目前頻道，伺服器重開後會消失。")
    public static class Sea extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            String search = StringUtil.joinStringFrom(splitted, 1).trim();
            final String[] words = search.split("\\s+", 2);
            final int type = switch (words[0].toLowerCase()) {
                case "item", "道具" -> 1;
                case "map", "地圖" -> 2;
                case "mob", "怪物" -> 3;
                case "npc" -> 4;
                default -> 0;
            };
            if (type != 0) {
                search = words.length > 1 ? words[1] : "";
            }
            // 上一個對話沒有正常結束時，不必先打 @ea 也能開啟
            NPCScriptManager.getInstance().dispose(c);
            NPCScriptManager.getInstance().start(c, 9010000, "npc/AdvancedSearch",
                    Map.of("searchType", type, "searchText", search));
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.DEBUG, args = "<代碼>", value = "測試精靈商人的購買錯誤訊息。")
    public static class Test2 extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            c.send(PlayerShopPacket.merchant_Buy_Error(Byte.parseByte(splitted[1])));
            return 1;

        }
    }

    @CommandInfo(category = CommandCategory.DEBUG, args = "<封包內容>", value = "將十六進位的封包傳送給自己的客戶端。")
    public static class Packet extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (splitted.length > 1) {
                c.send(ServerPacket.getPacketFromHexString(StringUtil.joinStringFrom(splitted, 1)));
            } else {
                c.getPlayer().dropMessage(6, "Please enter packet data!");
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.DEBUG, args = "<封包內容>", value = "將十六進位的封包當成自己送出的，交給伺服器處理。")
    public static class PacketToServer extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (splitted.length > 1) {
                c.getChannelServer().getServerHandler().messageReceived(c.getSession(), (Object) ServerPacket.getPacketFromHexString(StringUtil.joinStringFrom(splitted, 1)).getBytes());
            } else {
                c.getPlayer().dropMessage(6, "Please enter packet data!");
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.DEBUG, value = "開始記錄伺服器的 CPU 使用情況。")
    public static class StartProfiling extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            CPUSampler sampler = CPUSampler.getInstance();
            sampler.addIncluded("client");
            sampler.addIncluded("constants"); //or should we do Packages.constants etc.?
            sampler.addIncluded("database");
            sampler.addIncluded("handling");
            sampler.addIncluded("provider");
            sampler.addIncluded("scripting");
            sampler.addIncluded("server");
            sampler.addIncluded("tools");
            sampler.start();
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.DEBUG, args = "[檔案名稱]", value = "停止記錄 CPU 使用情況並存檔，不填時存到 odinprofile.txt。檔案已經存在時無法使用。")
    public static class StopProfiling extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            CPUSampler sampler = CPUSampler.getInstance();
            try {
                String filename = "odinprofile.txt";
                if (splitted.length > 1) {
                    filename = splitted[1];
                }
                File file = new File(filename);
                if (file.exists()) {
                    c.getPlayer().dropMessage(6, "The entered filename already exists, choose a different one");
                    return 0;
                }
                sampler.stop();
                FileWriter fw = new FileWriter(file, Encodings.NATIVE);
                sampler.save(fw, 1, 10);
                fw.close();
            } catch (IOException e) {
                // ERROR: the sampler is stopped and reset below either way, so
                // the profile this run collected is gone. Terse on purpose -
                // this only ever printed e.toString().
                LOG.log(System.Logger.Level.ERROR, "Error saving profile" + e);
            }
            sampler.reset();
            return 1;
        }
    }

    public abstract static class TestTimer extends CommandExecute {

        protected Timer toTest = null;

        @Override
        public int execute(final MapleClient c, String[] splitted) {
            final int sec = Integer.parseInt(splitted[1]);
            c.getPlayer().dropMessage(5, "Message will pop up in " + sec + " seconds.");
            final long oldMillis = System.currentTimeMillis();
            toTest.schedule(() -> {
                c.getPlayer().dropMessage(5, "Message has popped up in " + ((System.currentTimeMillis() - oldMillis) / 1000) + " seconds, expected was " + sec + " seconds");
            }, sec * 1000);
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.DEBUG, args = "<秒數>", value = "測試 EVENT 計時器，時間到會顯示訊息。")
    public static class TestEventTimer extends TestTimer {

        public TestEventTimer() {
            toTest = Timer.EVENT;
        }
    }

    @CommandInfo(category = CommandCategory.DEBUG, args = "<秒數>", value = "測試 CLONE 計時器，時間到會顯示訊息。")
    public static class TestCloneTimer extends TestTimer {

        public TestCloneTimer() {
            toTest = Timer.CLONE;
        }
    }

    @CommandInfo(category = CommandCategory.DEBUG, args = "<秒數>", value = "測試 ETC 計時器，時間到會顯示訊息。")
    public static class TestEtcTimer extends TestTimer {

        public TestEtcTimer() {
            toTest = Timer.ETC;
        }
    }

    @CommandInfo(category = CommandCategory.DEBUG, args = "<秒數>", value = "測試 MOB 計時器，時間到會顯示訊息。")
    public static class TestMobTimer extends TestTimer {

        public TestMobTimer() {
            toTest = Timer.MOB;
        }
    }

    @CommandInfo(category = CommandCategory.DEBUG, args = "<秒數>", value = "測試 MAP 計時器，時間到會顯示訊息。")
    public static class TestMapTimer extends TestTimer {

        public TestMapTimer() {
            toTest = Timer.MAP;
        }
    }

    @CommandInfo(category = CommandCategory.DEBUG, args = "<秒數>", value = "測試 WORLD 計時器，時間到會顯示訊息。")
    public static class TestWorldTimer extends TestTimer {

        public TestWorldTimer() {
            toTest = Timer.WORLD;
        }
    }

    @CommandInfo(category = CommandCategory.DEBUG, args = "<秒數>", value = "測試 BUFF 計時器，時間到會顯示訊息。")
    public static class TestBuffTimer extends TestTimer {

        public TestBuffTimer() {
            toTest = Timer.BUFF;
        }
    }
}
