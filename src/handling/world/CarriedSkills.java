package handling.world;

import client.MapleCharacter;
import handling.channel.ChannelServer;
import server.EquipEffects;

/**
 * Gives and takes the skills of items that count in the inventory or the
 * storage ({@link EquipEffects}).
 *
 * <p>Equipment is put on in one place, but items come and go in dozens: drops,
 * trades, shops, quests, scripts, the end of their time. So this compares
 * instead of asking each of them to report.
 */
final class CarriedSkills implements Runnable {

    static final int PERIOD = 500;

    @Override
    public void run() {
        if (!EquipEffects.hasCarriedSkills()) {
            return;
        }
        for (final ChannelServer channel : ChannelServer.getAllInstances()) {
            for (final MapleCharacter chr : channel.getPlayerStorage().getAllCharacters()) {
                if (chr.isEquipSkillsOutdated()) {
                    EquipEffects.refresh(chr);
                }
            }
        }
    }
}
