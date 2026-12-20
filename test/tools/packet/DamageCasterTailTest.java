package tools.packet;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.Collections;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import client.status.MonsterStatus;
import client.status.MonsterStatusEffect;
import tools.HexTool;
import tools.data.output.BAOSByteOutputStream;
import tools.data.output.GenericLittleEndianWriter;

/**
 * The bytes the launcher parses. Its own test uses the same two examples.
 */
class DamageCasterTailTest {

    private final ByteArrayOutputStream sink = new ByteArrayOutputStream();
    private final GenericLittleEndianWriter writer = new GenericLittleEndianWriter(new BAOSByteOutputStream(sink));

    private String written() {
        return HexTool.toString(sink.toByteArray()).trim();
    }

    private static MonsterStatusEffect effect(final MonsterStatus status, final int skill, final int caster) {
        final MonsterStatusEffect effect = new MonsterStatusEffect(status, 1, skill, null, false);
        effect.setCasterId(caster);
        return effect;
    }

    @Test
    @DisplayName("damage: skill 0, character, count, mark")
    void damage() {
        DamageCasterTail.writeDamage(writer, 0x01020304);
        assertEquals("00 00 00 00 04 03 02 01 01 00 00 00 43 41 53 54", written());
    }

    @Test
    @DisplayName("damage without a character adds nothing")
    void damageWithoutCaster() {
        DamageCasterTail.writeDamage(writer, 0);
        assertEquals(0, sink.size());
    }

    @Test
    @DisplayName("status: one pair per effect that has a caster")
    void status() {
        DamageCasterTail.writeStatus(writer, Arrays.asList(
                effect(MonsterStatus.POISON, 2101005, 7),
                effect(MonsterStatus.EMPTY, 0, 0),
                effect(MonsterStatus.WATK, 4121004, 0),
                effect(MonsterStatus.NINJA_AMBUSH, 4121004, 8)));
        assertEquals("0D 0F 20 00 07 00 00 00 AC E1 3E 00 08 00 00 00 02 00 00 00 43 41 53 54", written());
    }

    @Test
    @DisplayName("a monster without player effects keeps its packet")
    void nothing() {
        DamageCasterTail.writeStatus(writer, Collections.singletonList(effect(MonsterStatus.SUMMON, 0, 0)));
        assertEquals(0, sink.size());
    }
}
