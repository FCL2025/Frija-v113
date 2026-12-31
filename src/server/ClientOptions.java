package server;

import client.MapleClient;
import handling.MaplePacket;
import handling.channel.ChannelServer;
import java.util.function.UnaryOperator;
import tools.packet.CharacterPacket;

/**
 * Switches of Frija-TMSLauncher that the server decides for every player:
 * {@code tms.DoubleJump}, {@code tms.NoMeleeSwing}, {@code tms.NoActionLock},
 * {@code tms.PrimaryStatOnly}, {@code tms.SameSexMarriage}, {@code tms.NoSkillJobLimit},
 * {@code tms.NoCashGenderLimit}, {@code tms.AutoSkill} and {@code tms.JumpAttack}.
 *
 * <p>The client hooks these features at startup and only switches them, so
 * the packet can come at any time: it is sent when a character enters a
 * channel and again to everyone when a switch changes. A plain client ignores
 * it, and a launcher that never received it keeps the original behaviour.
 * The bits must stay the same as {@code Hook/ServerOptions.cpp}.
 */
public final class ClientOptions {

    public enum Option {
        DOUBLE_JUMP("tms.DoubleJump", 0, true,
                "二段跳：在空中再按一次跳躍鍵就使用二段跳，需要角色學會二段跳技能"),
        NO_MELEE_SWING("tms.NoMeleeSwing", 1, false,
                "近戰不揮空：弓、弩、拳套、火槍貼著怪物時照樣射擊和施放技能，不會變成揮打"),
        NO_ACTION_LOCK("tms.NoActionLock", 2, false,
                "攻擊後立刻操作：攻擊或被怪物撞到後，可以馬上換裝備、換頻道、進商城"),
        PRIMARY_STAT_ONLY("tms.PrimaryStatOnly", 3, false,
                "能力值只點主屬：自動配點把所有點數加到職業的主要屬性"),
        // The server checks this one as well: the proposal, the ring maker and the wedding NPC
        SAME_SEX_MARRIAGE("tms.SameSexMarriage", 4, false,
                "同性結婚：相同性別的角色也可以求婚和結婚，女性角色也能使用訂婚戒指盒"),
        // Only the client has this limit, see StatsHandling.distributeSP
        NO_SKILL_JOB_LIMIT("tms.NoSkillJobLimit", 5, false,
                "技能自由加點：一、二、三轉的技能點數沒有用完，也可以直接加後面轉職的技能"),
        // The cash shop checks this one as well, see CashItemInfo.genderEquals
        NO_CASH_GENDER_LIMIT("tms.NoCashGenderLimit", 6, false,
                "點裝不分性別：角色可以穿另一個性別的點數裝備，商城也能購買、試穿和送禮"),
        // The client casts them like a key, so the server can't tell and has nothing to check
        AUTO_SKILL("tms.AutoSkill", 7, false,
                "自動施放技能：技能視窗的增益和召喚技能會多一個自動按鈕，開啟後效果消失時自動再施放，城鎮裡會暫停"),
        JUMP_ATTACK("tms.JumpAttack", 8, false,
                "全職業跳打：所有職業都能在跳躍時使用普通攻擊和施放技能");

        public final String key;
        public final int bit;
        public final boolean defaultValue;
        /** For the settings page; it adds that the launcher is needed. */
        public final String description;

        Option(final String key, final int bit, final boolean defaultValue, final String description) {
            this.key = key;
            this.bit = bit;
            this.defaultValue = defaultValue;
            this.description = description;
        }

        /** {@code Settings.ini} is not validated at startup, so anything but true or false is the default. */
        boolean parse(final String value) {
            final String t = value == null ? "" : value.trim();
            if (t.equalsIgnoreCase("true")) {
                return true;
            }
            return !t.equalsIgnoreCase("false") && defaultValue;
        }
    }

    private ClientOptions() {
    }

    /** The bits of the packet, with {@code lookup} giving the value of a key or null. */
    static int flags(final UnaryOperator<String> lookup) {
        int flags = 0;
        for (final Option o : Option.values()) {
            if (o.parse(lookup.apply(o.key))) {
                flags |= 1 << o.bit;
            }
        }
        return flags;
    }

    /** The current value of a switch, for the server's own checks. */
    public static boolean isOn(final Option o) {
        return o.parse(ServerProperties.getProperty(o.key));
    }

    private static int flags() {
        return flags(ServerProperties::getProperty);
    }

    /** Synchronized with {@link #update}, so that a client never ends up with the old switches. */
    public static synchronized void sendTo(final MapleClient c) {
        c.send(CharacterPacket.clientOptions(flags()));
    }

    /** For {@link LiveSettings}, which has already put the new value into {@code ServerProperties}. */
    static synchronized String update() {
        final MaplePacket packet = CharacterPacket.clientOptions(flags());
        int players = 0;
        for (final ChannelServer cs : ChannelServer.getAllInstances()) {
            cs.broadcastPacket(packet);
            players += cs.getPlayerStorage().getAllCharacters().size();
        }
        return "已送給線上 " + players + " 位玩家";
    }
}
