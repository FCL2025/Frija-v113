package tools.packet;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import client.status.MonsterStatusEffect;
import tools.data.output.GenericLittleEndianWriter;

/**
 * Tells the client which player causes a damage number it can't attribute by
 * itself: the damage of a monster status (poison, venom, ambush, shadow web)
 * and everything in DAMAGE_MONSTER.
 *
 * <p>v113 has no field for this, so it goes <b>behind</b> the last field of the
 * packet, where the client never reads. Frija-TMSLauncher looks for it there
 * ({@code Hook/DamageNumber.cpp}) and needs it for the option that hides the
 * damage numbers of other players. Nothing may be written after it.
 *
 * <pre>
 * count x { int skill id, int character id }   skill id is 0 in DAMAGE_MONSTER
 * int count
 * int {@link #MARK}
 * </pre>
 */
final class DamageCasterTail {

    /**
     * The same value is in the launcher, change both or neither.
     */
    static final int MARK = 0x54534143;

    private DamageCasterTail() {
    }

    static void writeDamage(final GenericLittleEndianWriter writer, final int characterId) {
        if (characterId <= 0) {
            return;
        }
        writer.writeInt(0);
        writer.writeInt(characterId);
        writer.writeInt(1);
        writer.writeInt(MARK);
    }

    /**
     * Effects without a caster, such as the buffs of a monster, are left out.
     * The packet stays as it was if nothing remains.
     */
    static void writeStatus(final GenericLittleEndianWriter writer, final Collection<MonsterStatusEffect> effects) {
        // 先收集再寫：其他執行緒可能同時增減怪物的狀態，數量必須和實際寫出的筆數一致
        final List<int[]> casters = new ArrayList<>();
        for (final MonsterStatusEffect effect : effects) {
            final int characterId = effect.getCasterId();
            if (characterId > 0 && effect.getSkill() > 0) {
                casters.add(new int[]{effect.getSkill(), characterId});
            }
        }
        if (casters.isEmpty()) {
            return;
        }
        for (final int[] caster : casters) {
            writer.writeInt(caster[0]);
            writer.writeInt(caster[1]);
        }
        writer.writeInt(casters.size());
        writer.writeInt(MARK);
    }
}
