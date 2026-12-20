package server;

import client.MapleClient;
import handling.MaplePacket;
import handling.channel.ChannelServer;
import tools.packet.CharacterPacket;
import tools.packet.DamageCode;

/**
 * The highest damage of one hit of a player ({@code tms.MaxDamage}).
 *
 * <p>The client calculates the damage, so it has to know the cap: it is sent
 * when a character enters a channel and again to everyone when it changes.
 * Only Frija-TMSLauncher understands that packet. Without it the client keeps
 * its own cap of {@value #DEFAULT}, and a lower one is still enforced here.
 */
public final class DamageCap {

    public static final String KEY = "tms.MaxDamage";
    /** The cap of the original client. */
    public static final long DEFAULT = 199999;
    /** 15 digits: a JavaScript number is still exact, and so is the total of an attack in a long. */
    public static final long MAX = DamageCode.MAX_VALUE;

    private static volatile long cap = parse(ServerProperties.getProperty(KEY, ""));
    /** Since the server started. An attack may still be on its way when the cap is lowered. */
    private static volatile long highest = cap;

    private DamageCap() {
    }

    public static long get() {
        return cap;
    }

    /**
     * A summon that hits for more than this leads to a ban. Magic summons use
     * the magic attack of the player, which has no limit, so with
     * Frija-TMSLauncher they reach the cap. The original client has no cap for
     * summons, but stays below {@value #DEFAULT}.
     */
    public static long getSummonLimit() {
        return Math.max(highest, DEFAULT);
    }

    /** The value for a packet to the client. */
    public static int encode(final long damage) {
        return DamageCode.encode(damage, cap);
    }

    /** A damage value that the client sent. */
    public static long decode(final int code) {
        return DamageCode.decode(code, cap);
    }

    /** Synchronized with {@link #set}, so that a client never ends up with the old cap. */
    public static synchronized void sendTo(final MapleClient c) {
        c.send(CharacterPacket.damageCap(cap));
    }

    /** For {@link LiveSettings}, which has validated the value. */
    static synchronized String set(final String value) {
        cap = parse(value);
        highest = Math.max(highest, cap);
        final MaplePacket packet = CharacterPacket.damageCap(cap);
        for (final ChannelServer cs : ChannelServer.getAllInstances()) {
            cs.broadcastPacket(packet);
        }
        return "目前上限 " + cap;
    }

    /** {@code Settings.ini} is not validated at startup, so anything unusable is the default. */
    private static long parse(final String value) {
        try {
            final long n = Long.parseLong(value.trim());
            return n >= 1 && n <= MAX ? n : DEFAULT;
        } catch (final NumberFormatException e) {
            return DEFAULT;
        }
    }
}
