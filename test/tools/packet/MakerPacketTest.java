package tools.packet;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import java.io.ByteArrayOutputStream;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import server.MakerRecipe;
import server.MakerRecipe.Custom;
import server.MakerRecipe.Material;
import server.MakerRecipe.Quest;
import server.MakerRecipe.Reward;
import tools.data.output.BAOSByteOutputStream;
import tools.data.output.GenericLittleEndianWriter;

/** The bytes {@code Hook/ItemMaker.cpp} and {@code CUserLocal::OnMakerResult} read. */
class MakerPacketTest {

    private static void assertBytes(final String hex, final Consumer<GenericLittleEndianWriter> body) {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        body.accept(new GenericLittleEndianWriter(new BAOSByteOutputStream(out)));
        assertArrayEquals(HexFormat.of().parseHex(hex.replace(" ", "")), out.toByteArray(),
                () -> HexFormat.ofDelimiter(" ").formatHex(out.toByteArray()));
    }

    @Test
    @DisplayName("a changed and a disabled recipe")
    void recipes() {
        final MakerRecipe changed = new MakerRecipe(0x01020304, 9, 200, 2, 0x11, 0x22, 3, 0x33, 0x44, 0x55,
                List.of(new Quest(0x66, 3)), List.of(new Material(0x77, 0x88)), List.of(new Reward(0x99, 1, 7)));
        final MakerRecipe disabled = new MakerRecipe(5, 0, 0, 1, 0, 1, 0, 0, 0, 0, List.of(), List.of(), List.of());
        assertBytes("66000000 64000000 0200"
                + " 04030201 01 09 C8 02 03 22000000 11000000 33000000 44000000 55000000"
                + " 01 66000000 03000000 01 77000000 88000000 01 99000000 01000000 07000000"
                + " 05000000 00",
                out -> MakerPacket.writeRecipes(out, 102, 100, List.of(new Custom(true, changed), new Custom(false, disabled))));
    }

    @Test
    @DisplayName("without a change the packet is empty, which brings the original list back")
    void nothing() {
        assertBytes("00000000 00000000 0000", out -> MakerPacket.writeRecipes(out, 0, 0, List.of()));
    }

    @Test
    @DisplayName("the result of making an item")
    void created() {
        assertBytes("00000000 01000000 00 07000000 01000000 01000000 08000000 0A000000 01000000 09000000 01 0A000000 E8030000",
                out -> MakerPacket.writeCreated(out, 7, 1, List.of(new Material(8, 10)), List.of(9), 10, 1000));
        assertBytes("00000000 01000000 00 07000000 01000000 00000000 00000000 00 00000000",
                out -> MakerPacket.writeCreated(out, 7, 1, List.of(), List.of(), 0, 0));
    }
}
