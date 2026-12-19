package client.messages;

import client.MapleCharacter;
import client.MapleClient;
import handling.channel.ChannelServer;
import handling.world.Find;
import tools.StringUtil;

/**
 *
 * @author Emilyx3
 */
public class CommandProcessorUtil {

    /**
     * 依名稱找任一頻道的線上角色。找不到時直接告訴下指令的人原因，並回傳 null。
     */
    public static MapleCharacter findPlayer(final MapleClient c, final String name) {
        final int channel = Find.findChannel(name);
        if (channel == -10 || channel == -20) {
            c.getPlayer().dropMessage(6, "玩家 " + name + " 正在購物商城或拍賣，請等對方出來。");
            return null;
        }
        final ChannelServer cserv = ChannelServer.getInstance(channel);
        final MapleCharacter chr = cserv == null ? null : cserv.getPlayerStorage().getCharacterByName(name);
        if (chr == null) {
            c.getPlayer().dropMessage(6, "找不到玩家 " + name + "，對方必須在線上。");
        }
        return chr;
    }

    /**
     * 讀取必填的整數參數。缺少、不是數字或超出範圍時告訴下指令的人，並回傳 null。
     */
    public static Integer getIntArg(final MapleClient c, final String[] splitted, final int position,
            final int min, final int max, final String usage) {
        if (splitted.length > position) {
            try {
                final long value = Long.parseLong(splitted[position]);
                if (value >= min && value <= max) {
                    return (int) value;
                }
                c.getPlayer().dropMessage(6, "數值必須在 " + min + "～" + max + " 之間。");
                return null;
            } catch (final NumberFormatException e) {
                // 下面顯示用法
            }
        }
        c.getPlayer().dropMessage(6, "用法：" + usage);
        return null;
    }

    public static String joinAfterString(String splitted[], String str) {
        for (int i = 1; i < splitted.length; i++) {
            if (splitted[i].equalsIgnoreCase(str) && i + 1 < splitted.length) {
                return StringUtil.joinStringFrom(splitted, i + 1);
            }
        }
        return null;
    }

    public static int getOptionalIntArg(String splitted[], int position, int def) {
        if (splitted.length > position) {
            try {
                return Integer.parseInt(splitted[position]);
            } catch (NumberFormatException nfe) {
                return def;
            }
        }
        return def;
    }

    public static String getNamedArg(String splitted[], int startpos, String name) {
        for (int i = startpos; i < splitted.length; i++) {
            if (splitted[i].equalsIgnoreCase(name) && i + 1 < splitted.length) {
                return splitted[i + 1];
            }
        }
        return null;
    }

    public static Long getNamedLongArg(String splitted[], int startpos, String name) {
        String arg = getNamedArg(splitted, startpos, name);
        if (arg != null) {
            try {
                return Long.parseLong(arg);
            } catch (NumberFormatException nfe) {
                // swallow - we don't really care
            }
        }
        return null;
    }

    public static Integer getNamedIntArg(String splitted[], int startpos, String name) {
        String arg = getNamedArg(splitted, startpos, name);
        if (arg != null) {
            try {
                return Integer.parseInt(arg);
            } catch (NumberFormatException nfe) {
                // swallow - we don't really care
            }
        }
        return null;
    }

    public static int getNamedIntArg(String splitted[], int startpos, String name, int def) {
        Integer ret = getNamedIntArg(splitted, startpos, name);
        if (ret == null) {
            return def;
        }
        return ret.intValue();
    }

    public static Double getNamedDoubleArg(String splitted[], int startpos, String name) {
        String arg = getNamedArg(splitted, startpos, name);
        if (arg != null) {
            try {
                return Double.parseDouble(arg);
            } catch (NumberFormatException nfe) {
                // swallow - we don't really care
            }
        }
        return null;
    }
}
