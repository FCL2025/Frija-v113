package tools.packet;

import handling.MaplePacket;
import handling.SendPacketOpcode;
import java.util.ArrayList;
import java.util.List;
import server.MakerRecipe;
import server.MakerRecipe.Custom;
import server.MakerRecipe.Material;
import tools.data.output.GenericLittleEndianWriter;
import tools.data.output.MaplePacketLittleEndianWriter;

/**
 * The Maker skill (強化合成). The writers of the bodies are separate so that
 * they can be tested without a server.
 */
public final class MakerPacket {

    /** At most about 400 bytes each, so a packet stays far below its limit of 64 KB. */
    static final int ROWS_PER_PACKET = 100;

    /** What {@code CUserLocal::OnMakerResult} (0x97C12D) reads as success. */
    private static final int SUCCESS = 0;
    /** Unlocks the window without a message of the client, so the server can tell the reason. */
    private static final int FAILED = 3;

    private static final int CREATE = 1;
    private static final int CRYSTAL = 3;
    private static final int DISASSEMBLE = 4;

    private MakerPacket() {
    }

    /**
     * The changed recipes for {@code Hook/ItemMaker.cpp} of Frija-TMSLauncher.
     * v113 doesn't have this packet, a plain client ignores it. Without any
     * change it is one empty packet, which brings the original list back.
     */
    public static List<MaplePacket> recipes(final List<Custom> changes) {
        final List<MaplePacket> packets = new ArrayList<>();
        int before = 0;
        do {
            final List<Custom> part = changes.subList(before, Math.min(changes.size(), before + ROWS_PER_PACKET));
            final MaplePacketLittleEndianWriter out = new MaplePacketLittleEndianWriter();
            out.writeShort(SendPacketOpcode.MAKER_RECIPES.getValue());
            writeRecipes(out, changes.size(), before, part);
            packets.add(out.getPacket());
            before += part.size();
        } while (before < changes.size());
        return packets;
    }

    /** @param before rows in the packets ahead, so that the launcher starts over at 0 and notices a missing one */
    static void writeRecipes(final GenericLittleEndianWriter out, final int total, final int before, final List<Custom> rows) {
        out.writeInt(total);
        out.writeInt(before);
        out.writeShort(rows.size());
        rows.forEach(row -> writeRecipe(out, row));
    }

    private static void writeRecipe(final GenericLittleEndianWriter out, final Custom row) {
        final MakerRecipe r = row.recipe();
        out.writeInt(r.itemId());
        out.write(row.enabled() ? 1 : 0);
        if (!row.enabled()) {
            return;
        }
        out.write(r.jobs());
        out.write(r.reqLevel());
        out.write(r.skillLevel());
        out.write(r.tuc());
        out.writeInt(r.quantity());
        out.writeInt(r.meso());
        out.writeInt(r.catalyst());
        out.writeInt(r.reqItem());
        out.writeInt(r.reqEquip());
        out.write(r.quests().size());
        r.quests().forEach(q -> {
            out.writeInt(q.questId());
            out.writeInt(q.state());
        });
        writeMaterials(out, r.materials());
        out.write(r.rewards().size());
        r.rewards().forEach(w -> {
            out.writeInt(w.itemId());
            out.writeInt(w.count());
            out.writeInt(w.weight());
        });
    }

    private static void writeMaterials(final GenericLittleEndianWriter out, final List<Material> materials) {
        out.write(materials.size());
        materials.forEach(m -> {
            out.writeInt(m.itemId());
            out.writeInt(m.count());
        });
    }

    /** Without an answer the window waits for it until it is closed. */
    public static MaplePacket failed() {
        final MaplePacketLittleEndianWriter out = result();
        out.writeInt(FAILED);
        return out.getPacket();
    }

    /** @param catalyst 0 if none was used */
    public static MaplePacket created(final int item, final int count, final List<Material> materials,
            final List<Integer> gems, final int catalyst, final int fee) {
        final MaplePacketLittleEndianWriter out = result();
        writeCreated(out, item, count, materials, gems, catalyst, fee);
        return out.getPacket();
    }

    static void writeCreated(final GenericLittleEndianWriter out, final int item, final int count,
            final List<Material> materials, final List<Integer> gems, final int catalyst, final int fee) {
        out.writeInt(SUCCESS);
        out.writeInt(CREATE);
        out.write(0); // 1 = failed, the item is left out then
        out.writeInt(item);
        out.writeInt(count);
        out.writeInt(materials.size());
        materials.forEach(m -> {
            out.writeInt(m.itemId());
            out.writeInt(m.count());
        });
        out.writeInt(gems.size());
        gems.forEach(out::writeInt);
        out.write(catalyst > 0 ? 1 : 0);
        if (catalyst > 0) {
            out.writeInt(catalyst);
        }
        out.writeInt(fee);
    }

    public static MaplePacket crystal(final int crystal, final int trophy) {
        final MaplePacketLittleEndianWriter out = result();
        out.writeInt(SUCCESS);
        out.writeInt(CRYSTAL);
        out.writeInt(crystal);
        out.writeInt(trophy);
        return out.getPacket();
    }

    public static MaplePacket disassembled(final int equip, final int crystal, final int count) {
        final MaplePacketLittleEndianWriter out = result();
        out.writeInt(SUCCESS);
        out.writeInt(DISASSEMBLE);
        out.writeInt(equip);
        out.writeInt(1);
        out.writeInt(crystal);
        out.writeInt(count);
        out.writeInt(0); // no fee
        return out.getPacket();
    }

    private static MaplePacketLittleEndianWriter result() {
        final MaplePacketLittleEndianWriter out = new MaplePacketLittleEndianWriter();
        out.writeShort(SendPacketOpcode.MAKER_RESULT.getValue());
        return out;
    }
}
