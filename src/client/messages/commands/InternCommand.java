package client.messages.commands;

import client.MapleCharacter;
import client.MapleClient;
import client.SkillFactory;
import client.messages.CommandProcessorUtil;
import constants.ServerConstants;
import handling.channel.ChannelServer;
import handling.world.Broadcast;
import handling.world.Find;
import java.util.ArrayList;
import java.util.List;
import server.maps.MapleMap;
import tools.StringUtil;
import tools.packet.ChatPacket;

public class InternCommand {
        public static ServerConstants.PlayerGMRank getPlayerLevelRequired() {
        return ServerConstants.PlayerGMRank.INTERN;
    }
        
    @CommandInfo(category = CommandCategory.PLAYER, args = "<玩家> <原因>", value = "永久封鎖玩家的帳號。GM 等級 2 以上使用時，會一起封鎖 IP 和 MAC。對方在別的頻道時不會立即斷線。")
    public static class Ban extends CommandExecute {

        protected boolean hellban = false;

        private String getCommand() {
            return "Ban";
        }

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (splitted.length < 2) {
                c.getPlayer().dropMessage(5, "[Syntax] !" + getCommand() + " <玩家> <原因>");
                return 0;
            }
            StringBuilder sb = new StringBuilder(c.getPlayer().getName());
            sb.append(" banned ").append(splitted[1]).append(": ").append(StringUtil.joinStringFrom(splitted, 2));
            MapleCharacter target = c.getChannelServer().getPlayerStorage().getCharacterByName(splitted[1]);
            if (target != null) {
                if (c.getPlayer().getGMLevel() > target.getGMLevel() || c.getPlayer().isAdmin()) {
                    sb.append(" (IP: ").append(target.getClient().getSessionIPAddress()).append(")");
                    if (target.ban(sb.toString(), c.getPlayer().isAdmin(), false, hellban)) {
                        c.getPlayer().dropMessage(6, "[" + getCommand() + "] 成功封鎖 " + splitted[1] + ".");
                        return 1;
                    } else {
                        c.getPlayer().dropMessage(6, "[" + getCommand() + "] 封鎖失敗.");
                        return 0;
                    }
                } else {
                    c.getPlayer().dropMessage(6, "[" + getCommand() + "] May not ban GMs...");
                    return 1;
                }
            } else {
                if (MapleCharacter.ban(splitted[1], sb.toString(), false, c.getPlayer().isAdmin() ? 250 : c.getPlayer().getGMLevel(), splitted[0].equals("!hellban"))) {
                    c.getPlayer().dropMessage(6, "[" + getCommand() + "] 成功離線封鎖 " + splitted[1] + ".");
                    return 1;
                } else {
                    c.getPlayer().dropMessage(6, "[" + getCommand() + "] 封鎖失敗 " + splitted[1]);
                    return 0;
                }
            }
        }
    }

    @CommandInfo(category = CommandCategory.PLAYER, args = "<玩家>", value = "解除帳號封鎖，並一起解除 IP 和 MAC 封鎖。")
    public static class UnBan extends CommandExecute {

        protected boolean hellban = false;

        private String getCommand() {
            return "UnBan";
        }

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (splitted.length < 2) {
                c.getPlayer().dropMessage(6, "[Syntax] !" + getCommand() + " <原因>");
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

    @CommandInfo(category = CommandCategory.PLAYER, args = "[-f] <玩家>", value = "將本頻道的玩家踢下線。加上 -f 會強制清除角色的登入狀態，用於卡住的角色。")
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
    @CommandInfo(category = CommandCategory.QUERY, args = "<玩家>", value = "查看玩家的等級、職業、名聲、位置、能力值和楓幣。對方會收到被觀察的通知，也不能查看 GM 等級比你高的人。")
    public static class spy extends GMCommand.spy {
    }

    /** 切換玩家的禁言狀態。換頻道或重新登入都不會解除，伺服器重開後清空。 */
    @CommandInfo(category = CommandCategory.PLAYER, args = "<玩家>", value = "禁言玩家，再輸入一次就會解除。重新登入不會解除，伺服器重開後才會清空。")
    public static class Mute extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            if (splitted.length < 2) {
                c.getPlayer().dropMessage(6, "用法：!mute <玩家>（再打一次解除）");
                return 0;
            }
            final MapleCharacter victim = CommandProcessorUtil.findPlayer(c, splitted[1]);
            if (victim == null) {
                return 0;
            }
            if (victim.getGMLevel() >= c.getPlayer().getGMLevel()) {
                c.getPlayer().dropMessage(6, "不能禁言同級或更高權限的人。");
                return 0;
            }
            victim.setMuted(!victim.isMuted());
            victim.dropMessage(6, victim.isMuted() ? "你已被 GM 禁言。" : "你的禁言已解除。");
            c.getPlayer().dropMessage(6, victim.getName() + (victim.isMuted() ? " 已禁言。" : " 已解除禁言。"));
            return 1;
        }
    }

    /** 禁言目前地圖上的一般玩家；全部都已禁言時改為全部解除。 */
    @CommandInfo(category = CommandCategory.PLAYER, value = "禁言目前地圖上的所有一般玩家。全部都已禁言時，會改為全部解除。")
    public static class MuteMap extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            final List<MapleCharacter> players = new ArrayList<>();
            boolean mute = false;
            for (final MapleCharacter chr : c.getPlayer().getMap().getCharactersThreadsafe()) {
                if (!chr.isStaff() && !chr.isClone()) {
                    players.add(chr);
                    mute |= !chr.isMuted();
                }
            }
            if (players.isEmpty()) {
                c.getPlayer().dropMessage(6, "這張地圖沒有一般玩家。");
                return 0;
            }
            for (final MapleCharacter chr : players) {
                chr.setMuted(mute);
                chr.dropMessage(6, mute ? "你已被 GM 禁言。" : "你的禁言已解除。");
            }
            c.getPlayer().dropMessage(6, (mute ? "已禁言 " : "已解除禁言 ") + players.size() + " 位玩家。");
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.QUERY, value = "只列出目前頻道的線上角色名稱。")
    public static class online1 extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            c.getPlayer().dropMessage(6, "上線的角色 頻道-" + c.getChannel() + ":");
            c.getPlayer().dropMessage(6, c.getChannelServer().getPlayerStorage().getOnlinePlayers(true));
            return 1;
        }
    }
    
    @CommandInfo(category = CommandCategory.QUERY, value = "列出目前頻道的線上角色，包含 ID、等級、職業和地圖。GM 等級比你高的不會列出。")
    public static class online extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
          int total = 0;
          int curConnected = c.getChannelServer().getConnectedClients();  
          c.getPlayer().dropMessage(6, "-------------------------------------------------------------------------------------");  
           c.getPlayer().dropMessage(6, new StringBuilder().append("頻道: ").append(c.getChannelServer().getChannel()).append(" 線上人數: ").append(curConnected).toString());
            total += curConnected;
            for (MapleCharacter chr : c.getChannelServer().getPlayerStorage().getAllCharacters()) {    
                if (chr != null && c.getPlayer().getGMLevel() >= chr.getGMLevel()) {
                        StringBuilder ret = new StringBuilder();
                        ret.append(" 角色暱稱 ");
                        ret.append(StringUtil.getRightPaddedStr(chr.getName(), ' ', 13));
                        ret.append(" ID: ");
                        ret.append(chr.getId());
                        ret.append(" 等級: ");
                        ret.append(StringUtil.getRightPaddedStr(String.valueOf(chr.getLevel()), ' ', 3));
                        ret.append(" 職業: ");
                        ret.append(chr.getJob());
                        if (chr.getMap() != null) {
                        ret.append(" 地圖: ");
                        ret.append(chr.getMapId()+ " - "+ chr.getMap().getMapName().toString());
                        c.getPlayer().dropMessage(6, ret.toString());
                    }
                   }
                }
            c.getPlayer().dropMessage(6, new StringBuilder().append("當前伺服器總計線上人數: ").append(total).toString());
            c.getPlayer().dropMessage(6, "-------------------------------------------------------------------------------------");
            return 1;
        }
    }

    @CommandInfo(category = CommandCategory.MAP, args = "<地圖代碼/玩家> [地圖代碼]", value = "只填地圖代碼時，自己傳送到該地圖。只填玩家時，自己傳送到對方身邊，對方在別的頻道也可以。兩個都填時，將本頻道的玩家傳送到該地圖。")
    public static class Warp extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            MapleCharacter victim = c.getChannelServer().getPlayerStorage().getCharacterByName(splitted[1]);
            if (victim != null) {
                if (splitted.length == 2) {
                    c.getPlayer().changeMap(victim.getMap(), victim.getMap().findClosestSpawnpoint(victim.getPosition()));
                } else {
                    MapleMap target = ChannelServer.getInstance(c.getChannel()).getMapFactory().getMap(Integer.parseInt(splitted[2]));
                    victim.changeMap(target, target.getPortal(0));
                }
            } else {
                try {
                    victim = c.getPlayer();
                    int ch = Find.findChannel(splitted[1]);
                    if (ch < 0) {
                        MapleMap target = c.getChannelServer().getMapFactory().getMap(Integer.parseInt(splitted[1]));
                        c.getPlayer().changeMap(target, target.getPortal(0));
                    } else {
                        victim = ChannelServer.getInstance(ch).getPlayerStorage().getCharacterByName(splitted[1]);
                        c.getPlayer().dropMessage(6, "Cross changing channel. Please wait.");
                        if (victim.getMapId() != c.getPlayer().getMapId()) {
                            final MapleMap mapp = c.getChannelServer().getMapFactory().getMap(victim.getMapId());
                            c.getPlayer().changeMap(mapp, mapp.getPortal(0));
                        }
                        c.getPlayer().changeChannel(ch);
                    }
                } catch (Exception e) {
                    c.getPlayer().dropMessage(6, "Something went wrong " + e.getMessage());
                    return 0;
                }
            }
            return 1;
        }
    }
    @CommandInfo(category = CommandCategory.CHAT, args = "<訊息>", value = "傳送訊息給所有線上的 GM。")
    public static class CnGM extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {

                Broadcast.broadcastGMMessage(ChatPacket.serverNotice(5, "<GM聊天視窗>" + "頻道" + c.getPlayer().getClient().getChannel() + " [" + c.getPlayer().getName()+ "] : " + StringUtil.joinStringFrom(splitted, 1)).getBytes());
            
            return 1;
        }
    }
    
        @CommandInfo(category = CommandCategory.CHARACTER, value = "開啟管理員隱身。")
        public static class Hide extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            SkillFactory.getSkill(9001004).getEffect(1).applyTo(c.getPlayer());
            c.getPlayer().dropMessage(6, "管理員隱藏 = 開啟 \r\n 解除請輸入!unhide");
            return 0;
        }
    }

    @CommandInfo(category = CommandCategory.CHARACTER, value = "解除管理員隱身。")
    public static class UnHide extends CommandExecute {

        @Override
        public int execute(MapleClient c, String[] splitted) {
            c.getPlayer().unhide();
                c.getPlayer().dropMessage(6,"管理員隱藏 = 關閉 \r\n 開啟請輸入!hide");
            return 1;
        }
    }
}