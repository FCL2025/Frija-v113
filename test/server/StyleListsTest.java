package server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Pattern;
import javax.script.Invocable;
import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StyleListsTest {

    private static final String GOOD = "<imgdir name=\"x.img\"><imgdir name=\"info\"/><imgdir name=\"default\"><canvas name=\"face\"/></imgdir></imgdir>";
    private static final String INSIDE_INFO = "<imgdir name=\"x.img\"><imgdir name=\"info\"><imgdir name=\"default\"><canvas name=\"face\"/></imgdir></imgdir></imgdir>";
    private static final String EMPTY = "<imgdir name=\"x.img\"><imgdir name=\"default\"/></imgdir>";

    @TempDir
    Path wz;

    private void style(final String directory, final int id, final String content) throws IOException {
        final Path dir = Files.createDirectories(wz.resolve(directory));
        Files.writeString(dir.resolve(String.format("%08d.img.xml", id)), content);
    }

    private StyleLists sample() throws IOException {
        for (int color = 0; color < 8; color++) {
            style("Character.wz/Hair", 30000 + color, GOOD);
            style("Character2.wz/Hair", 61000 + color, GOOD);
            style("Character.wz/Face", 20000 + color * 100, GOOD);
            style("Character2.wz/Face", 27005 + color * 100, GOOD);
        }
        style("Character.wz/Hair", 30010, GOOD);
        style("Character2.wz/Hair", 37361, GOOD);
        style("Character2.wz/Hair", 37363, GOOD);
        style("Character2.wz/Hair", 37364, INSIDE_INFO);
        style("Character2.wz/Hair", 32000, EMPTY);
        style("Character2.wz/Face", 53001, INSIDE_INFO);
        style("Character2.wz/Face", 80000, GOOD);
        // A hair among the faces, which the client never finds
        style("Character2.wz/Face", 42000, GOOD);
        // The part with the highest number wins, also if it is damaged
        style("Character.wz/Face", 21000, GOOD);
        style("Character2.wz/Face", 21000, "<imgdir");
        return StyleLists.scan(wz.toFile(), (done, total) -> { });
    }

    private static String template() throws IOException {
        return Files.readString(Path.of("Libs/templates/造型.js"));
    }

    @Test
    @DisplayName("finds the styles of all parts with their colors")
    void scan() throws IOException {
        final StyleLists lists = sample();
        assertEquals(List.of(List.of(30000, 30010), List.of(37360, 61000), List.of()), lists.hairs());
        assertEquals(List.of(List.of(20000), List.of(27005), List.of(80000)), lists.faces());
        assertEquals(Map.of(30010, List.of(0), 37360, List.of(1, 3), 80000, List.of(0)), lists.fewColors());
        assertEquals(3, lists.unusable());
    }

    @Test
    @DisplayName("keeps the settings of the old script, and doing it again changes nothing")
    void settings() throws Exception {
        final StyleLists lists = sample();
        final String fresh = lists.generate(template(), "var cost = 12345;\r\nvar PER_GROUP = 50; // x\r\nvar hairs = [];");
        assertTrue(fresh.contains("var cost = 12345;"));
        assertTrue(fresh.contains("var PER_GROUP = 50; // 預覽視窗"));
        assertTrue(fresh.contains("37360: [1, 3]"));
        assertEquals(fresh, lists.generate(template(), fresh));

        final String first = lists.generate(template(), null);
        assertTrue(first.contains("var cost = 0;") && first.contains("var PER_GROUP = 100;"));
        assertEquals(first, lists.generate(template(), "var PER_GROUP = 20;"));
    }

    @Test
    @DisplayName("the template can be written as BIG5, and the script in git was made from it")
    void inStep() throws Exception {
        final Charset big5 = Charset.forName("BIG5");
        assertTrue(big5.newEncoder().canEncode(template()));
        final String script = Files.readString(Path.of("Libs/scripts/custom/07_造型/造型.js"), big5).replace("\r\n", "\n");
        final String template = template().replace("\r\n", "\n");
        assertEquals(template.split("var PER_GROUP")[1], script.split("var PER_GROUP")[1]);
        assertEquals(template.split("var cost")[0], script.split("var cost")[0]);
    }

    /** What the script uses of {@code NPCConversationManager}. */
    public static final class Conversation {

        public String text;
        public int[] styles;
        public int hair = 30003;
        public int face = 20300;

        public Conversation getPlayer() {
            return this;
        }

        public int getHair() {
            return hair;
        }

        public int getFace() {
            return face;
        }

        public void setHair(final int id) {
            hair = id;
        }

        public void setFace(final int id) {
            face = id;
        }

        public void sendSimple(final String s) {
            text = s;
        }

        public void sendStyle(final String s, final int[] ids) {
            text = s;
            styles = ids;
        }

        public void dispose() {
            text = null;
        }
    }

    @Test
    @DisplayName("the generated script works, with styles that don't have every color")
    void run() throws Exception {
        final ScriptEngine engine = new ScriptEngineManager().getEngineByName("nashorn");
        final Conversation cm = new Conversation();
        engine.put("cm", cm);
        engine.eval(sample().generate(template(), null));
        final Invocable js = (Invocable) engine;
        js.invokeFunction("start");
        assertTrue(cm.text.contains(" 女生髮型#l") && cm.text.contains(" 共用臉型#l"));
        assertFalse(cm.text.contains("共用髮型"));

        // Women's hairs: the color stays, 37360 has it as well
        choose(js, 1);
        assertEquals(List.of(37363, 61003), list(cm.styles));
        choose(js, 0);
        assertEquals(37363, cm.hair);
        choose(js, 10);
        assertEquals(List.of(37361, 37363), list(cm.styles));
        choose(js, 0);

        // Men's hairs: 30010 has only the first color
        choose(js, 0);
        assertEquals(List.of(30001, 30010), list(cm.styles));
        choose(js, 1);
        choose(js, 10);
        assertTrue(cm.text.contains("只有一種顏色"));

        choose(js, 6);
        assertEquals(List.of(27305), list(cm.styles));
        choose(js, 0);
        assertEquals(27305, cm.face);
        choose(js, 11);
        assertEquals(8, cm.styles.length);
    }

    @Test
    @DisplayName("long lists are split, and the part with the current style is marked")
    void groups() throws Exception {
        final List<Integer> men = new ArrayList<>();
        for (int id = 30000; men.size() < 250; id += 10) {
            men.add(id);
        }
        final StyleLists lists = new StyleLists(List.of(men, List.of(31000), List.of()),
                List.of(List.of(20000), List.of(21000), List.of()), Map.of(), 0);
        final ScriptEngine engine = new ScriptEngineManager().getEngineByName("nashorn");
        final Conversation cm = new Conversation();
        cm.hair = 37003;
        engine.put("cm", cm);
        engine.eval(lists.generate(template(), null));
        final Invocable js = (Invocable) engine;
        js.invokeFunction("start");
        choose(js, 0);
        assertTrue(cm.text.contains("1 - 100#l") && cm.text.contains("201 - 250#l"));
        assertFalse(cm.text.contains("你現在的髮型"));
        choose(js, 1);
        assertEquals(100, cm.styles.length);
        assertEquals(31003, cm.styles[0]);
        choose(js, 99);
        assertEquals(31993, cm.hair);
        // Back at the list, not at the start
        assertTrue(cm.text.contains("換好了") && cm.text.contains("#r101 - 200#b#l"));
        choose(js, 2);
        assertEquals(50, cm.styles.length);
    }

    @Test
    @DisplayName("uses only pictures that the client has")
    void pictures() throws Exception {
        final ScriptEngine engine = new ScriptEngineManager().getEngineByName("nashorn");
        final Conversation cm = new Conversation();
        engine.put("cm", cm);
        engine.eval(sample().generate(template(), null));
        ((Invocable) engine).invokeFunction("start");
        final var pictures = new TreeSet<String>();
        final var m = Pattern.compile("#f([^#]+)#").matcher(cm.text);
        while (m.find()) {
            pictures.add(m.group(1).replaceFirst("^Effect/CharacterEff\\.img/", ""));
        }
        // Looked up in Effect.wz of v113, a missing one can close the client
        final List<String> known = List.of("1052203/0/0", "1052203/1/0", "1052203/2/0", "1052203/3/0", "1052203/4/0",
                "1052203/5/0", "1112901/1/0", "1112902/0/0", "1112903/0/0", "1112904/0/0", "1112904/2/0");
        assertEquals(List.of(), pictures.stream().filter(p -> !known.contains(p)).toList());
    }

    private static void choose(final Invocable js, final int selection) throws Exception {
        js.invokeFunction("action", 1, 0, selection);
    }

    private static List<Integer> list(final int[] ids) {
        final List<Integer> out = new ArrayList<>();
        for (final int id : ids) {
            out.add(id);
        }
        return out;
    }
}
