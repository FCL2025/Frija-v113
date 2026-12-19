package server;

import handling.channel.ChannelServer;
import handling.world.Broadcast;
import java.util.function.ObjIntConsumer;
import java.util.function.ToIntFunction;
import tools.packet.ChatPacket;

/**
 * {@code !setrate} 的限時倍率：套用到所有頻道，時間到自動還原。伺服器重開後不保留。
 */
public enum TimedRate {

    EXP("經驗", ChannelServer::getExpRate, ChannelServer::setExpRate),
    DROP("掉寶", ChannelServer::getDropRate, ChannelServer::setDropRate),
    MESO("楓幣", ChannelServer::getMesoRate, ChannelServer::setMesoRate);

    private final String label;
    private final TimedOverride<ChannelServer> override;

    TimedRate(final String label, final ToIntFunction<ChannelServer> getter, final ObjIntConsumer<ChannelServer> setter) {
        this.label = label;
        this.override = new TimedOverride<>(getter, setter);
    }

    /**
     * @param name 中文名稱，或 exp / drop / meso
     * @return 沒有這種倍率時為 null
     */
    public static TimedRate find(final String name) {
        for (final TimedRate rate : values()) {
            if (rate.label.equals(name) || rate.name().equalsIgnoreCase(name)) {
                return rate;
            }
        }
        return null;
    }

    public void start(final int rate, final int minutes) {
        final int round = override.begin(ChannelServer.getAllInstances(), rate);
        broadcast(label + "倍率調整為 " + rate + " 倍，持續 " + minutes + " 分鐘。");
        Timer.ETC.schedule(() -> {
            if (override.end(round)) {
                broadcast("限時" + label + "倍率已結束。");
            }
        }, minutes * 60_000L);
    }

    private static void broadcast(final String message) {
        Broadcast.broadcastMessage(ChatPacket.serverNotice(6, message).getBytes());
    }
}
