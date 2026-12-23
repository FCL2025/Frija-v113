package handling.world;

import client.MapleCharacter;
import client.MapleClient;
import handling.channel.ChannelServer;
import handling.channel.handler.InventoryHandler;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import server.EquipEffects;
import server.maps.MapleMap;
import server.maps.MapleMapItem;
import server.maps.MapleMapObject;

/**
 * Lets pets loot everything within the {@code pet_loot_range} of
 * {@link EquipEffects} around their owner.
 *
 * <p>The client only lets a pet take what it walks over, so the server does it.
 * The timer only finds out who has something to do; the looting itself waits
 * for its turn among the player's packets, because both change the inventory.
 */
final class PetLoot implements Runnable {

    static final int PERIOD = 200;

    /** Characters whose turn has not come yet, so that a slow one doesn't pile up. */
    private final Set<Integer> waiting = ConcurrentHashMap.newKeySet();

    @Override
    public void run() {
        if (!EquipEffects.hasPetRanges()) {
            return;
        }
        for (final ChannelServer channel : ChannelServer.getAllInstances()) {
            for (final MapleCharacter chr : channel.getPlayerStorage().getAllCharacters()) {
                final MapleMap map = chr.getMap();
                if (map == null || map.getItemsSize() == 0 || chr.getPet(0) == null || EquipEffects.petRange(chr) == 0
                        || !waiting.add(chr.getId())) {
                    continue;
                }
                final MapleClient c = chr.getClient();
                try {
                    c.getSession().execute(() -> {
                        waiting.remove(chr.getId());
                        loot(c, chr);
                    });
                } catch (final RuntimeException e) {
                    // The server is shutting down
                    waiting.remove(chr.getId());
                }
            }
        }
    }

    private static void loot(final MapleClient c, final MapleCharacter chr) {
        final MapleMap map = chr.getMap();
        final double range = EquipEffects.petRange(chr);
        // Changed the channel or left the game in the meantime
        if (c.getPlayer() != chr || map == null || range == 0 || !chr.isAlive() || chr.getPet(0) == null) {
            return;
        }
        for (final MapleMapObject drop : map.getItemsInRange(chr.getPosition(), range * range)) {
            InventoryHandler.vacuumWithPet(c, chr, (MapleMapItem) drop, 0);
        }
    }
}
