package provider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import provider.WzXML.XMLWZFile;

class XMLWZFileTest {

    @TempDir
    Path wz;

    private void write(final String path, final int value) throws IOException {
        final Path file = wz.resolve(path + ".xml");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "<imgdir name=\"a\"><int name=\"v\" value=\"" + value + "\"/></imgdir>");
    }

    private static int value(final MapleDataProvider provider, final String path) {
        return MapleDataTool.getInt("v", provider.getData(path));
    }

    private XMLWZFile open() {
        return new XMLWZFile(wz.resolve("Character.wz").toFile());
    }

    @Test
    @DisplayName("numbered parts belong to the WZ file, the highest number wins")
    void parts() throws IOException {
        write("Character.wz/Hair/1.img", 1);
        write("Character.wz/Hair/2.img", 1);
        write("Character.wz/Cap/5.img", 1);
        write("Character2.wz/Hair/2.img", 2);
        write("Character2.wz/Hair/3.img", 2);
        write("Character10.wz/Hair/3.img", 10);
        write("Character2.wz.partial/Hair/4.img", 9);
        final XMLWZFile file = open();
        assertEquals(1, value(file, "Hair/1.img"));
        assertEquals(2, value(file, "Hair/2.img"));
        assertEquals(10, value(file, "Hair/3.img"));
        assertThrows(RuntimeException.class, () -> file.getData("Hair/4.img"));

        assertEquals(2, file.getRoot().getSubdirectories().size());
        final MapleDataDirectoryEntry hair = (MapleDataDirectoryEntry) file.getRoot().getEntry("Hair");
        assertEquals(3, hair.getFiles().size());
        assertNotNull(hair.getEntry("3.img"));
    }

    @Test
    @DisplayName("refresh finds new parts and files, and keeps the old list if the directory is gone")
    void refresh() throws IOException {
        write("Character.wz/Hair/1.img", 1);
        final XMLWZFile file = open();
        write("Character2.wz/Hair/2.img", 2);
        assertThrows(RuntimeException.class, () -> file.getData("Hair/2.img"));
        file.refresh();
        assertEquals(2, value(file, "Hair/2.img"));

        Files.move(wz.resolve("Character.wz"), wz.resolve("old"));
        final MapleDataDirectoryEntry before = file.getRoot();
        assertThrows(RuntimeException.class, file::refresh);
        assertEquals(before, file.getRoot());
    }

    @Test
    @DisplayName("the name without number")
    void baseName() {
        assertEquals("Character", XMLWZFile.baseName("Character.wz"));
        assertEquals("Character", XMLWZFile.baseName("Character2.wz"));
        assertEquals("Character", XMLWZFile.baseName("Character99.wz"));
        assertNull(XMLWZFile.baseName("Character2.wz.partial"));
        assertNull(XMLWZFile.baseName("readme.txt"));
    }

    @Test
    @DisplayName("LONG values of newer clients are read as int")
    void longValues() throws IOException {
        final Path file = wz.resolve("Character.wz/Ring/1.img.xml");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "<imgdir name=\"a\"><long name=\"v\" value=\"480\"/><long name=\"big\" value=\"9999999999\"/>"
                + "<int name=\"low\" value=\"-2147483648\"/></imgdir>");
        final MapleData ring = open().getData("Ring/1.img");
        assertEquals(480, MapleDataTool.getInt("v", ring));
        assertEquals(480, MapleDataTool.getIntConvert("v", ring, 0));
        assertEquals(Integer.MAX_VALUE, MapleDataTool.getInt("big", ring, 0));
        assertEquals(Integer.MIN_VALUE, MapleDataTool.getInt("low", ring));
    }
}
