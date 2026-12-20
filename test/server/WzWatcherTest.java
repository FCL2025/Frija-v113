package server;

import static org.junit.jupiter.api.Assertions.assertEquals;

import client.Skill;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class WzWatcherTest {

    @Test
    @DisplayName("a change is assigned to its WZ file, numbered or not")
    void affected() {
        final Path hair = Path.of("Character2.wz", "Hair", "00071657.img.xml");
        assertEquals(Set.of("Character"), WzWatcher.affected(StandardWatchEventKinds.ENTRY_CREATE, hair));
        assertEquals(Set.of("Character"), WzWatcher.affected(StandardWatchEventKinds.ENTRY_MODIFY, hair));
        assertEquals(Set.of("String"), WzWatcher.affected(StandardWatchEventKinds.ENTRY_DELETE, Path.of("String.wz")));
    }

    @Test
    @DisplayName("directories that only got a new file, and files the server doesn't read, are ignored")
    void ignored() {
        assertEquals(Set.of(), WzWatcher.affected(StandardWatchEventKinds.ENTRY_MODIFY, Path.of("Character2.wz", "Hair")));
        assertEquals(Set.of(), WzWatcher.affected(StandardWatchEventKinds.ENTRY_CREATE, Path.of("Sound.wz", "Bgm00.img.xml")));
        assertEquals(Set.of(), WzWatcher.affected(StandardWatchEventKinds.ENTRY_CREATE, Path.of("Map.wz.partial", "a.img.xml")));
    }

    @Test
    @DisplayName("too many changes at once mean everything")
    void overflow() {
        assertEquals(WzReload.sources(), WzWatcher.affected(StandardWatchEventKinds.OVERFLOW, null));
    }

    @Test
    @DisplayName("a skill that was read again is still the same key")
    void skillKey() {
        assertEquals(new Skill(1001004), new Skill(1001004));
        assertEquals(new Skill(1001004).hashCode(), new Skill(1001004).hashCode());
    }
}
