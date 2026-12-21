package client.messages.commands;

import client.MapleCharacter;
import constants.ServerConstants.PlayerGMRank;
import client.MapleClient;
import client.messages.CommandProcessorUtil;
import handling.MaplePacket;
import handling.MapleServerHandler;
import handling.RecvPacketOpcode;
import handling.SendPacketOpcode;
import handling.channel.ChannelServer;
import handling.world.Broadcast;
import handling.world.World;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import scripting.EventInstanceManager;
import scripting.EventManager;
import scripting.PortalScriptManager;
import scripting.ReactorScriptManager;
import scripting.ScriptCache;
import scripting.ScriptEncodingCheck;
import server.LiveSettings;
import server.MapleShopFactory;
import server.MapleSquad;
import server.ShutdownServer;
import server.TimedRate;
import server.Timer;
import server.WzReload;
import server.events.MapleEvent;
import server.events.MapleEventType;
import server.life.MapleMonsterInformationProvider;
import server.quest.MapleQuest;
import tools.StringUtil;
import java.util.concurrent.ScheduledFuture;
import tools.packet.ChatPacket;

/**
 * ADMIN 指令：伺服器層級的公告、重載、關機、頻道倍率與活動。由 AdminCommand 拆出。
 *
 * @author Emilyx3
 */
public class AdminServerCommands {

    private static final System.Logger LOG = System.getLogger(AdminServerCommands.class.getName());

    public static PlayerGMRank getPlayerLevelRequired() {
        return PlayerGMRank.ADMIN;
    }

    @CommandInfo(category = CommandCategory.SERVER, value = "關閉並儲存所有頻道的精靈商人。")
    public static class Shutdown_01 extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            for (handling.channel.ChannelServer cserv : handling.channel.ChannelServer.getAllInstances()) {
                cserv.closeAllMerchant();
            }
            c.getPlayer().dropMessage(6, "精靈商人儲存完畢.");
            return 1;

        }
    }

    @CommandInfo(category = CommandCategory.SERVER, value = "立即關閉伺服器。")
    public static class Shutdown_02 extends CommandExecute {

        private static Thread t = null;

        @Override
        public int execute(MapleClient c, String[] splitted) {
            c.getPlayer().dropMessage(6, "關閉中...");
            if (t == null || !t.isAlive()) {
                t = new Thread(server.ShutdownServer.getInstance());
                t.start();
            } else {
                c.getPlayer().dropMessage(6, "已在執行中...");
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.SERVER, args = "<分鐘>", value = "在指定的時間後關閉伺服器，每分鐘公告一次。再輸入一次可以修改剩餘時間。")
    public static class ShutdownTime extends CommandExecute {

        private static ScheduledFuture<?> ts = null;
        private int minutesLeft = 0;
       private static Thread t = null;

        public int execute(MapleClient c, String[] splitted) {
            minutesLeft = Integer.parseInt(splitted[1]);
             c.getPlayer().dropMessage(6, "伺服器即將在" + minutesLeft + "分鐘後關閉. 請盡速關閉精靈商人 並下線.");
            if (ts == null && (t == null || !t.isAlive())) {
                t = new Thread(ShutdownServer.getInstance());
                ts = Timer.EVENT.register(() -> {
                    if (minutesLeft == 0) {
        ShutdownServer.getInstance();
                        t.start();
                        ts.cancel(false);
        return;
                    }
                    Broadcast.broadcastMessage(ChatPacket.serverNotice(0, "伺服器即將在 " + minutesLeft + "分鐘後關閉. 請盡速關閉精靈商人 並下線.").getBytes());;
                    LOG.log(System.Logger.Level.INFO, "伺服器即將在 " + minutesLeft + "分鐘後關閉.");
                    minutesLeft--;
                }, 60000);
            } else {
                c.getPlayer().dropMessage(6, "好吧真拿你沒辦法..伺服器關閉時間修改...請等待關閉完畢..請勿強制關閉服務器..否則後果自負!");
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.SERVER, value = "立即儲存所有頻道的角色資料。")
    public static class saveall extends CommandExecute {
        /**
         * 計數以前是這個指令類別的 private 欄位。{@code CommandProcessor} 反射時每個
         * 指令類別只 new 一個實例並存進 map 重複使用，所以那個欄位從來不歸零——第二次
         * 打 {@code !saveall} 印出來的是累計值——而且兩個 GM 同時打還會互相加到對方的
         * 數字上。改成區域變數，一次呼叫一份計數。
         *
         * <p>迴圈本身也收斂到 {@link ChannelServer#saveAll()}：那是自動存檔走的同一條
         * 路，以前這裡自己抄了一份，而且第二個參數傳的是 {@code fromcs = true}，會把
         * 角色位置寫成 {@code chr.mapid}——那個欄位只在換頻道／進商城時更新，對頻道上
         * 的角色來說就是「登入時的地圖」。GM 看到的訊息不變。
         */
        @Override
        public int execute(MapleClient c, String[] splitted) {
            int p = 0;
            for (ChannelServer cserv : ChannelServer.getAllInstances()) {
                p += cserv.saveAll();
            }
            c.getPlayer().dropMessage("[保存] "+p+"個玩家數據保存到數據中.");
            return 0;
        }
    }

    @CommandInfo(category = CommandCategory.SERVER, value = "重新讀取要記錄封包的 IP 清單。")
    public static class ReloadIPMonitor extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            MapleServerHandler.reloadLoggedIPs();
            return 1;
        }

    }

    @CommandInfo(category = CommandCategory.CHAT, args = "<訊息>", value = "用自己的名字向所有頻道發送公告。")
    public static class Say extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (splitted.length > 1) {
                StringBuilder sb = new StringBuilder();
                sb.append("[");
                sb.append(c.getPlayer().getName());
                sb.append("] ");
                sb.append(StringUtil.joinStringFrom(splitted, 1));
                Broadcast.broadcastMessage(ChatPacket.serverNotice(6, sb.toString()).getBytes());
            } else {
                c.getPlayer().dropMessage(6, "指令規則: !say <message>");
                return 0;
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.EVENT, value = "隨機安排一個活動，10 分鐘後自動開始。Settings.ini 的 tms.Events 要包含 AutomatedEvent。")
    public static class StartAutoEvent extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            final EventManager em = c.getChannelServer().getEventSM().getEventManager("AutomatedEvent");
            if (em != null) {
                em.scheduleRandomEvent();
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.EVENT, value = "立即開始目前地圖的活動，要先用 !scheduleevent 開放。")
    public static class SetEvent extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            MapleEvent.onStartEvent(c.getPlayer());
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.EVENT, value = "關閉活動入場，要在活動地圖內使用。接著用 !setevent 開始活動。")
    public static class StartEvent extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (c.getChannelServer().getEvent() == c.getPlayer().getMapId()) {
                MapleEvent.setEvent(c.getChannelServer(), false);
                c.getPlayer().dropMessage(5, "Started the event and closed off");
                return 1;
            } else {
                c.getPlayer().dropMessage(5, "!scheduleevent must've been done first, and you must be in the event map.");
                return 0;
            }
        }
    }

    @CommandInfo(category = CommandCategory.EVENT, args = "<活動名稱>", value = "在目前頻道開放活動入場並公告。活動名稱可以是採果子、打瓶蓋、奇幻忍耐、魔法森林猜繩子、小小考驗或滾雪球。")
    public static class ScheduleEvent extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            final MapleEventType type = MapleEventType.getByString(splitted[1]);
            if (type == null) {
                final StringBuilder sb = new StringBuilder("沒有這個活動，可以輸入的活動名稱：");
                for (MapleEventType t : MapleEventType.values()) {
                    sb.append(t.command).append("、");
                }
                c.getPlayer().dropMessage(5, sb.substring(0, sb.length() - 1));
                return 0;
            }
            final String msg = MapleEvent.scheduleEvent(type, c.getChannelServer());
            if (msg.length() > 0) {
                c.getPlayer().dropMessage(5, msg);
                return 0;
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.CHAT, args = "<玩家> <訊息>", value = "用本頻道玩家的名義發送廣播。")
    public static class SpeakMega extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            MapleCharacter victim = c.getChannelServer().getPlayerStorage().getCharacterByName(splitted[1]);
            Broadcast.broadcastSmega(ChatPacket.serverNotice(3, victim == null ? c.getChannel() : victim.getClient().getChannel(), victim == null ? splitted[1] : victim.getName() + " : " + StringUtil.joinStringFrom(splitted, 2), true).getBytes());
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.CHAT, args = "<玩家> <訊息>", value = "讓本頻道的玩家說出指定的話。")
    public static class Speak extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            MapleCharacter victim = c.getChannelServer().getPlayerStorage().getCharacterByName(splitted[1]);
            if (victim == null) {
                c.getPlayer().dropMessage(5, "找不到 '" + splitted[1]);
                return 0;
            } else {
                victim.getMap().broadcastMessage(ChatPacket.getChatText(victim.getId(), StringUtil.joinStringFrom(splitted, 2), victim.isGM(), 0));
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.CHAT, args = "<訊息>", value = "讓目前地圖上的其他人都說出指定的話。")
    public static class SpeakMap extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            for (MapleCharacter victim : c.getPlayer().getMap().getCharactersThreadsafe()) {
                if (victim.getId() != c.getPlayer().getId()) {
                    victim.getMap().broadcastMessage(ChatPacket.getChatText(victim.getId(), StringUtil.joinStringFrom(splitted, 1), victim.isGM(), 0));
                }
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.CHAT, args = "<訊息>", value = "讓目前頻道的其他人都說出指定的話。")
    public static class SpeakChn extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            for (MapleCharacter victim : c.getChannelServer().getPlayerStorage().getAllCharacters()) {
                if (victim.getId() != c.getPlayer().getId()) {
                    victim.getMap().broadcastMessage(ChatPacket.getChatText(victim.getId(), StringUtil.joinStringFrom(splitted, 1), victim.isGM(), 0));
                }
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.CHAT, args = "<訊息>", value = "讓所有頻道的其他人都說出指定的話。")
    public static class SpeakWorld extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            for (ChannelServer cserv : ChannelServer.getAllInstances()) {
                for (MapleCharacter victim : cserv.getPlayerStorage().getAllCharacters()) {
                    if (victim.getId() != c.getPlayer().getId()) {
                        victim.getMap().broadcastMessage(ChatPacket.getChatText(victim.getId(), StringUtil.joinStringFrom(splitted, 1), victim.isGM(), 0));
                    }
                }
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.CHAT, args = "<訊息>", value = "傳送便條給目前頻道的所有玩家。")
    public static class SendAllNote extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {

            if (splitted.length >= 1) {
                String text = StringUtil.joinStringFrom(splitted, 1);
                for (MapleCharacter mch : c.getChannelServer().getPlayerStorage().getAllCharacters()) {
                    c.getPlayer().sendNote(mch.getName(), text);
                }
            } else {
                c.getPlayer().dropMessage(6, "Use it like this, !sendallnote <text>");
                return 0;
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.CHAT, value = "開啟或關閉廣播道具的禁用狀態。顯示 Enabled 表示已經禁用。")
    public static class TMegaphone extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            World.toggleMegaphoneMuteState();
            c.getPlayer().dropMessage(6, "Megaphone state : " + (c.getChannelServer().getMegaphoneMuteState() ? "Enabled" : "Disabled"));
            return 1;
        }
    }

    /** 所有頻道的限時倍率，時間到自動還原。 */
    @CommandInfo(category = CommandCategory.SERVER, args = "<經驗/掉寶/楓幣> <倍率> <分鐘>", value = "暫時調整所有頻道的倍率並公告，時間到會自動還原。")
    public static class SetRate extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            final String usage = "!setrate <經驗/掉寶/楓幣> <倍率> <分鐘>";
            final TimedRate type = splitted.length > 1 ? TimedRate.find(splitted[1]) : null;
            if (type == null) {
                c.getPlayer().dropMessage(6, "用法：" + usage);
                return 0;
            }
            final Integer rate = CommandProcessorUtil.getIntArg(c, splitted, 2, 1, 100000, usage);
            final Integer minutes = rate == null ? null : CommandProcessorUtil.getIntArg(c, splitted, 3, 1, 10080, usage);
            if (minutes == null) {
                return 0;
            }
            type.start(rate, minutes);
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.SERVER, args = "<倍率> [all]", value = "調整目前頻道的經驗倍率，加上 all 會套用到所有頻道。伺服器重開後還原。")
    public static class ExpRate extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (splitted.length > 1) {
                final int rate = Integer.parseInt(splitted[1]);
                if (splitted.length > 2 && splitted[2].equalsIgnoreCase("all")) {
                    for (ChannelServer cserv : ChannelServer.getAllInstances()) {
                        cserv.setExpRate(rate);
                    }
                } else {
                    c.getChannelServer().setExpRate(rate);
                }
                c.getPlayer().dropMessage(6, "Exprate has been changed to " + rate + "x");
            } else {
                c.getPlayer().dropMessage(6, "Syntax: !exprate <number> [all]");
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.SERVER, args = "<倍率> [all]", value = "調整目前頻道的掉寶倍率，加上 all 會套用到所有頻道。伺服器重開後還原。")
    public static class DropRate extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (splitted.length > 1) {
                final int rate = Integer.parseInt(splitted[1]);
                if (splitted.length > 2 && splitted[2].equalsIgnoreCase("all")) {
                    for (ChannelServer cserv : ChannelServer.getAllInstances()) {
                        cserv.setDropRate(rate);
                    }
                } else {
                    c.getChannelServer().setDropRate(rate);
                }
                c.getPlayer().dropMessage(6, "Drop Rate has been changed to " + rate + "x");
            } else {
                c.getPlayer().dropMessage(6, "Syntax: !droprate <number> [all]");
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.SERVER, args = "<倍率> [all]", value = "調整目前頻道的楓幣倍率，加上 all 會套用到所有頻道。伺服器重開後還原。")
    public static class MesoRate extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (splitted.length > 1) {
                final int rate = Integer.parseInt(splitted[1]);
                if (splitted.length > 2 && splitted[2].equalsIgnoreCase("all")) {
                    for (ChannelServer cserv : ChannelServer.getAllInstances()) {
                        cserv.setMesoRate(rate);
                    }
                } else {
                    c.getChannelServer().setMesoRate(rate);
                }
                c.getPlayer().dropMessage(6, "Meso Rate has been changed to " + rate + "x");
            } else {
                c.getPlayer().dropMessage(6, "Syntax: !mesorate <number> [all]");
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.SERVER, args = "<倍率> [all]", value = "調整目前頻道的點數倍率，加上 all 會套用到所有頻道。伺服器重開後還原。")
    public static class CashRate extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (splitted.length > 1) {
                final int rate = Integer.parseInt(splitted[1]);
                if (splitted.length > 2 && splitted[2].equalsIgnoreCase("all")) {
                    for (ChannelServer cserv : ChannelServer.getAllInstances()) {
                        cserv.setCashRate(rate);
                    }
                } else {
                    c.getChannelServer().setCashRate(rate);
                }
                c.getPlayer().dropMessage(6, "Cash Rate has been changed to " + rate + "x");
            } else {
                c.getPlayer().dropMessage(6, "Syntax: !cashrate <number> [all]");
            }
            return 1;
        }
    }

    // 刻意保留：!listsquads 這個指令被停用了（CommandProcessor 只反射沒被註解掉的內部類別，
    // 所以整個類別註解起來就等於移除指令）。內容本身仍然成立——它用到的 MapleSquad 方法都還在——
    // 只是要復活的話得補上 import java.util.Map.Entry。
    /*    public static class ListSquads extends CommandExecute {

     @Override
     public int execute(MapleClient c, String[] splitted) {
     for (Entry<String, MapleSquad> squads : c.getChannelServer().getAllSquads().entrySet()) {
     c.getPlayer().dropMessage(5, "TYPE: " + squads.getKey() + ", Leader: " + squads.getValue().getLeader().getName() + ", status: " + squads.getValue().getStatus() + ", numMembers: " + squads.getValue().getSquadSize() + ", numBanned: " + squads.getValue().getBannedMemberSize());
     }
     return 1;
     }
     }*/
    @CommandInfo(category = CommandCategory.EVENT, value = "解散目前頻道的所有遠征隊。")
    public static class ClearSquads extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            final Collection<MapleSquad> squadz = new ArrayList<>(c.getChannelServer().getAllSquads().values());
            for (MapleSquad squads : squadz) {
                squads.clear();
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.EVENT, args = "<事件名稱> <屬性> <值>", value = "修改事件和其所有副本的指定屬性。")
    public static class SetInstanceProperty extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            EventManager em = c.getChannelServer().getEventSM().getEventManager(splitted[1]);
            if (em == null || em.getInstances().size() <= 0) {
                c.getPlayer().dropMessage(5, "none");
            } else {
                em.setProperty(splitted[2], splitted[3]);
                for (EventInstanceManager eim : em.getInstances()) {
                    eim.setProperty(splitted[2], splitted[3]);
                }
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.EVENT, args = "<事件名稱> <屬性>", value = "顯示事件所有副本的指定屬性。")
    public static class ListInstanceProperty extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            EventManager em = c.getChannelServer().getEventSM().getEventManager(splitted[1]);
            if (em == null || em.getInstances().size() <= 0) {
                c.getPlayer().dropMessage(5, "none");
            } else {
                for (EventInstanceManager eim : em.getInstances()) {
                    c.getPlayer().dropMessage(5, "Event " + eim.getName() + ", eventManager: " + em.getName() + " iprops: " + eim.getProperty(splitted[2]) + ", eprops: " + em.getProperty(splitted[2]));
                }
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.EVENT, args = "<事件名稱>", value = "列出事件目前進行中的副本，包含人數、怪物數和剩餘時間。")
    public static class ListInstances extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            EventManager em = c.getChannelServer().getEventSM().getEventManager(StringUtil.joinStringFrom(splitted, 1));
            if (em == null || em.getInstances().size() <= 0) {
                c.getPlayer().dropMessage(5, "none");
            } else {
                for (EventInstanceManager eim : em.getInstances()) {
                    c.getPlayer().dropMessage(5, "Event " + eim.getName() + ", charSize: " + eim.getPlayers().size() + ", dcedSize: " + eim.getDisconnected().size() + ", mobSize: " + eim.getMobs().size() + ", eventManager: " + em.getName() + ", timeLeft: " + eim.getTimeLeft() + ", iprops: " + eim.getProperties().toString() + ", eprops: " + em.getProperties().toString());
                }
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.EVENT, value = "離開目前的副本。")
    public static class LeaveInstance extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (c.getPlayer().getEventInstance() == null) {
                c.getPlayer().dropMessage(5, "You are not in one");
            } else {
                c.getPlayer().getEventInstance().unregisterPlayer(c.getPlayer());
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.EVENT, args = "<事件名稱> <副本名稱>", value = "加入指定的副本。")
    public static class StartInstance extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (c.getPlayer().getEventInstance() != null) {
                c.getPlayer().dropMessage(5, "You are in one");
            } else if (splitted.length > 2) {
                EventManager em = c.getChannelServer().getEventSM().getEventManager(splitted[1]);
                if (em == null || em.getInstance(splitted[2]) == null) {
                    c.getPlayer().dropMessage(5, "Not exist");
                } else {
                    em.getInstance(splitted[2]).registerPlayer(c.getPlayer());
                }
            } else {
                c.getPlayer().dropMessage(5, "!startinstance [eventmanager] [eventinstance]");
            }
            return 1;

        }
    }

    @CommandInfo(category = CommandCategory.EVENT, value = "顯示自己所在副本的資料。")
    public static class EventInstance extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (c.getPlayer().getEventInstance() == null) {
                c.getPlayer().dropMessage(5, "none");
            } else {
                EventInstanceManager eim = c.getPlayer().getEventInstance();
                c.getPlayer().dropMessage(5, "Event " + eim.getName() + ", charSize: " + eim.getPlayers().size() + ", dcedSize: " + eim.getDisconnected().size() + ", mobSize: " + eim.getMobs().size() + ", eventManager: " + eim.getEventManager().getName() + ", timeLeft: " + eim.getTimeLeft() + ", iprops: " + eim.getProperties().toString() + ", eprops: " + eim.getEventManager().getProperties().toString());
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.CHAT, args = "[m/c/w] [n/p/l/nv/v/b] <訊息>", value = "發送公告。範圍 m 是目前地圖，c 是目前頻道，w 是所有頻道，不填時為所有頻道。樣式 n 是藍色公告，p 是彈出視窗，l 是廣播，v 是粉紅色，nv 是粉紅色並加上 [Notice]，b 是淺藍色，不填時為藍色公告。")
    public static class Notice extends CommandExecute {

        private static int getNoticeType(String typestring) {
            if (typestring.equals("n")) {
                return 0;
            } else if (typestring.equals("p")) {
                return 1;
            } else if (typestring.equals("l")) {
                return 2;
            } else if (typestring.equals("nv")) {
                return 5;
            } else if (typestring.equals("v")) {
                return 5;
            } else if (typestring.equals("b")) {
                return 6;
            }
            return -1;
        }

        @Override
        public int execute(MapleClient c, String[] splitted) {
            int joinmod = 1;
            int range = -1;
            if (splitted[1].equals("m")) {
                range = 0;
            } else if (splitted[1].equals("c")) {
                range = 1;
            } else if (splitted[1].equals("w")) {
                range = 2;
            }

            int tfrom = 2;
            if (range == -1) {
                range = 2;
                tfrom = 1;
            }
            int type = getNoticeType(splitted[tfrom]);
            if (type == -1) {
                type = 0;
                joinmod = 0;
            }
            StringBuilder sb = new StringBuilder();
            if (splitted[tfrom].equals("nv")) {
                sb.append("[Notice]");
            } else {
                sb.append("");
            }
            joinmod += tfrom;
            sb.append(StringUtil.joinStringFrom(splitted, joinmod));

            MaplePacket packet = ChatPacket.serverNotice(type, sb.toString());
            if (range == 0) {
                c.getPlayer().getMap().broadcastMessage(packet);
            } else if (range == 1) {
                ChannelServer.getInstance(c.getChannel()).broadcastPacket(packet);
            } else if (range == 2) {
                Broadcast.broadcastMessage(packet.getBytes());
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.CHAT, args = "<m/c/w> <訊息>", value = "發送黃色訊息。m 是目前地圖，c 是目前頻道，w 是所有頻道。")
    public static class Yellow extends CommandExecute {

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
                range = 2;
            }
            MaplePacket packet = ChatPacket.yellowChat((splitted[0].equals("!y") ? ("[" + c.getPlayer().getName() + "] ") : "") + StringUtil.joinStringFrom(splitted, 2));
            if (range == 0) {
                c.getPlayer().getMap().broadcastMessage(packet);
            } else if (range == 1) {
                ChannelServer.getInstance(c.getChannel()).broadcastPacket(packet);
            } else if (range == 2) {
                Broadcast.broadcastMessage(packet.getBytes());
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.CHAT, args = "<m/c/w> <訊息>", value = "用途和 !yellow 相同，並加上自己的名字。")
    public static class Y extends Yellow {
    }

    @CommandInfo(category = CommandCategory.SERVER, value = "重新讀取封包代碼。")
    public static class ReloadOps extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            SendPacketOpcode.reloadValues();
            RecvPacketOpcode.reloadValues();
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.SERVER, value = "重新讀取怪物和反應爐的掉寶資料。")
    public static class ReloadDrops extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            MapleMonsterInformationProvider.getInstance().clearDrops();
            ReactorScriptManager.getInstance().clearDrops();
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.SERVER, value = "重新讀取傳送點腳本。")
    public static class ReloadPortal extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            PortalScriptManager.getInstance().clearScripts();
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.SERVER, value = "重新讀取商店資料。")
    public static class ReloadShops extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            MapleShopFactory.getInstance().clear();
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.SERVER, value = "重新讀取所有頻道的事件腳本。")
    public static class ReloadEvents extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            // Before the channels rebuild their EventScriptManagers, not
            // after: they compile through ScriptCache, so a stale entry left
            // here would be handed straight back to the new managers and the
            // edited file would never take effect.
            ScriptCache.clearKind("event");
            for (ChannelServer instance : ChannelServer.getAllInstances()) {
                instance.reloadEvents();
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.SERVER, value = "重新讀取任務資料和任務腳本。")
    public static class ReloadQuests extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            MapleQuest.clearQuests();
            // The WZ quest data and the quest scripts are two different
            // things, but nobody typing this means only one of them, and
            // before the scripts were cached the file was re-read on every
            // conversation anyway.
            ScriptCache.clearKind("quest");
            return 1;
        }
    }

    /**
     * Re-reads Settings.ini and applies whatever differs from what the server
     * is running. The watcher does the same by itself a couple of seconds
     * after the file is saved; this is the "now, and tell me what happened"
     * version.
     */
    @CommandInfo(category = CommandCategory.SERVER, value = "重新讀取 Settings.ini 並套用有變更的設定。")
    public static class ReloadSettings extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            final List<LiveSettings.Outcome> outcomes;
            try {
                outcomes = LiveSettings.applyFile();
            } catch (final IOException e) {
                c.getPlayer().dropMessage(6, "[設定] 讀取 Settings.ini 失敗：" + e.getMessage());
                return 0;
            }
            if (outcomes.isEmpty()) {
                c.getPlayer().dropMessage(6, "[設定] Settings.ini 和執行中的設定一致，沒有要套用的。");
                return 1;
            }
            for (final LiveSettings.Outcome o : outcomes) {
                c.getPlayer().dropMessage(6, "[設定] " + o.key() + (o.ok() ? " 已套用" : " 未套用")
                        + (o.message() == null ? "" : "：" + o.message()));
            }
            return 1;
        }
    }

    /** Reads all WZ data again. {@link server.WzWatcher} does it by itself for the files that change. */
    @CommandInfo(category = CommandCategory.SERVER, value = "重新讀取所有 WZ 資料。")
    public static class ReloadWz extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            for (final String message : WzReload.reload(WzReload.sources())) {
                c.getPlayer().dropMessage(6, "[WZ] " + message);
            }
            return 1;
        }
    }

    /**
     * Drops every compiled script, so the next player to run one re-reads the
     * file. This is what {@code !reloadportal} and {@code !reloadevents} do for
     * their own kind; NPC, quest and reactor scripts have no reload of their
     * own because they never needed one - until they were cached, every
     * conversation read the file off disk.
     *
     * <p>It does not touch a live conversation: those are per-MapleClient
     * scopes owned by the handler thread of the player they belong to, so a
     * player who is mid-dialogue finishes it in the old script and gets the
     * new one on the next one (or at once, with {@code @解卡}).
     */
    @CommandInfo(category = CommandCategory.SERVER, value = "清除所有腳本的快取，下次執行時重新讀取檔案。")
    public static class ReloadScripts extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            PortalScriptManager.getInstance().clearScripts();
            final int dropped = ScriptCache.clear();
            c.getPlayer().dropMessage(6, "[腳本] 已清掉 " + dropped + " 支已編譯腳本，下次執行時重讀檔案。");
            return 1;
        }
    }

    /**
     * Re-runs the script health scan, and it is a superset of the one the
     * server does at startup: startup only strict-decodes BIG5 (~0.4 s), this
     * also hands every script to Nashorn for compilation (~4 s in total).
     * Both failures look the same in game - a script that is not BIG5 is read
     * as an empty file, and one that will not compile never defines its entry
     * point, so either way the NPC or quest just stops answering and
     * {@code Log_Script_Except.rtf} only says {@code No such function action}.
     * This is the way to find out that is what happened.
     *
     * <p>The sweep blocks this handler thread for those ~4 s, which is
     * harmless: MINA's {@code ExecutorFilter} runs one task per session at a
     * time, so only the GM who typed the command waits.
     */
    @CommandInfo(category = CommandCategory.SERVER, value = "檢查所有腳本的編碼和語法，並列出不會生效的腳本，大約需要 4 秒。")
    public static class CheckScripts extends CommandExecute {

        private static final int MAX_LISTED = 15;

        @Override
        public int execute(MapleClient c, String[] splitted) {
            final ScriptEncodingCheck.Result result = ScriptEncodingCheck.scan();
            if (result.ok()) {
                c.getPlayer().dropMessage(6, "[腳本] " + result.total() + " 支腳本都讀得到也編得過，沒有問題。");
                return 1;
            }
            c.getPlayer().dropMessage(6, "[腳本] " + result.total() + " 支腳本中有 " + result.badCount()
                    + " 支不會生效（不是 BIG5 " + result.notBig5().size()
                    + " 支、編不過 " + result.notCompiling().size() + " 支）：");
            int shown = 0;
            for (String path : result.bad()) {
                if (shown >= MAX_LISTED) {
                    c.getPlayer().dropMessage(6, "…以及其他 " + (result.badCount() - shown) + " 支（完整清單見伺服器 console 或管理面板）");
                    break;
                }
                c.getPlayer().dropMessage(6, path);
                shown++;
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.CHAT, args = "<訊息>", value = "更換所有頻道畫面上方的跑馬燈訊息。")
    public static class ServerMessage extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            Collection<ChannelServer> cservs = ChannelServer.getAllInstances();
            String outputMessage = StringUtil.joinStringFrom(splitted, 1);
            for (ChannelServer cserv : cservs) {
                cserv.setServerMessage(outputMessage);
            }
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.MAP, args = "<地圖代碼>", value = "從所有頻道卸載地圖，下次有人進入時重新讀取。地圖上有人時無法使用。")
    public static class ReloadMap extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            final int mapId = Integer.parseInt(splitted[1]);
            for (ChannelServer cserv : ChannelServer.getAllInstances()) {
                if (cserv.getMapFactory().isMapLoaded(mapId) && cserv.getMapFactory().getMap(mapId).getCharactersSize() > 0) {
                    c.getPlayer().dropMessage(5, "There exists characters on channel " + cserv.getChannel());
                    return 0;
                }
            }
            for (ChannelServer cserv : ChannelServer.getAllInstances()) {
                if (cserv.getMapFactory().isMapLoaded(mapId)) {
                    cserv.getMapFactory().removeMap(mapId);
                }
            }
            return 1;
        }
    }
}
