package handling.world;

import handling.channel.ChannelServer;
import server.EquipEffects;
import server.maps.MapleMap;

/**
 * Respawns monsters on the maps with an effect of {@link EquipEffects}.
 *
 * <p>{@link Respawn} runs every 3 seconds, so 9 seconds become 9 or 12 there,
 * and 8.2 or 7.5 seconds are impossible. These maps are looked at often enough
 * to keep the time that the panel shows. All other maps stay with {@link Respawn}.
 */
final class FieldRespawn implements Runnable {

    static final int PERIOD = 250;

    @Override
    public void run() {
        if (EquipEffects.isEmpty()) {
            return;
        }
        for (final ChannelServer channel : ChannelServer.getAllInstances()) {
            for (final MapleMap map : channel.getMapFactory().getAllMaps()) {
                if (map.characterSize() > 0) {
                    final EquipEffects.Effect effect = EquipEffects.of(map);
                    if (effect != null) {
                        map.respawn(effect, PERIOD);
                    }
                }
            }
        }
    }
}
