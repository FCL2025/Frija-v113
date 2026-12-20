package tools.packet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import client.status.MonsterStatus;
import client.status.MonsterStatusEffect;
import tools.HexTool;
import tools.data.output.MaplePacketLittleEndianWriter;

/** 客戶端讀燃燒的格式與其他狀態不同：0x78F6D3 與 0x790369。 */
class BurnStatusTest {

    private static final String ENTRY = "01 00 00 00 07 00 00 00 E8 03 00 00 00 00 00 00";

    private static MonsterStatusEffect effect(final MonsterStatus status, final int x, final int skill, final int caster) {
        final MonsterStatusEffect effect = new MonsterStatusEffect(status, x, skill, null, false);
        effect.setCasterId(caster);
        return effect;
    }

    private static String spawn(final List<MonsterStatusEffect> effects) {
        final MaplePacketLittleEndianWriter writer = new MaplePacketLittleEndianWriter();
        MobPacket.writeMonsterStatus(writer, effects);
        return HexTool.toString(writer.getPacket().getBytes()).trim();
    }

    private static MonsterStatusEffect burn() {
        return effect(MonsterStatus.BURN, 1000, 5211004, 7);
    }

    @Test
    @DisplayName("施放：清單後面是延遲與次數，最後是施放者")
    void apply() {
        final String packet = HexTool.toString(MobPacket.applyMonsterStatus(1, burn()).getBytes()).trim();
        assertTrue(packet.contains("00 00 00 08 " + ENTRY + " 00 00 01 "), packet);
        assertTrue(packet.endsWith("43 41 53 54"), packet);
    }

    @Test
    @DisplayName("解除：要列出是誰的燃燒")
    void cancel() {
        final String packet = HexTool.toString(MobPacket.cancelMonsterStatus(1, burn()).getBytes()).trim();
        assertTrue(packet.endsWith("00 00 00 08 01 00 00 00 07 00 00 00 01"), packet);
    }

    @Test
    @DisplayName("解除其他狀態的封包不變")
    void cancelOther() {
        final String packet = HexTool.toString(MobPacket.cancelMonsterStatus(1, effect(MonsterStatus.STUN, 1, 5101002, 7)).getBytes()).trim();
        assertEquals(2 + 4 + 16 + 1, (packet.length() + 1) / 3);
    }

    @Test
    @DisplayName("怪物出現：沒有燃燒時筆數是 0")
    void spawnWithoutBurn() {
        assertTrue(spawn(Collections.emptyList()).endsWith("00 00 00 08 00 00 00 00"));
    }

    @Test
    @DisplayName("怪物出現：燃燒在其他狀態之後，SUMMON 在最後")
    void spawnOrder() {
        final String packet = spawn(List.of(effect(MonsterStatus.SUMMON, 0, 0, 0), burn(), effect(MonsterStatus.HYPNOTIZE, 1, 5221009, 8)));
        assertTrue(packet.endsWith("01 00 91 AA 4F 00 01 00 " + ENTRY + " 00 00"), packet);
    }
}
