package server.panel;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import server.StyleLists;
import tools.Encodings;

/**
 * Writes a script from its template in {@code Libs/templates} and the WZ data
 * of the server. So far only {@code custom/07_造型/造型.js}, see {@link StyleLists}.
 *
 * <p>It runs in a thread of its own and the page asks how far it is: the first
 * read of 30,000 files can take minutes, because an antivirus scans each one.
 */
final class GeneratorsApi {

    private static final System.Logger LOG = System.getLogger(GeneratorsApi.class.getName());
    private static final String STYLES = "07_造型/造型.js";
    /** UTF-8, unlike the scripts, and outside of their directory, because it is none. */
    private static final Path STYLES_TEMPLATE = Path.of("Libs", "templates", "造型.js");
    private static final Path BACKUP = Path.of("backup", "scripts");

    /** What the page shows. Replaced as a whole, so that a reader never sees half of a change. */
    private record State(boolean running, int done, int total, Map<String, Object> result, String error) {
    }

    private static volatile State styles = new State(false, 0, 0, null, null);

    private GeneratorsApi() {
    }

    static void register(final Router r) {
        r.get("/api/generators/styles", req -> styles());
        r.post("/api/generators/styles", req -> start());
    }

    private static Map<String, Object> styles() {
        final State s = styles;
        return Json.obj("script", STYLES, "running", s.running(), "done", s.done(), "total", s.total(),
                "result", s.result(), "error", s.error());
    }

    private static synchronized Map<String, Object> start() {
        if (styles.running()) {
            throw new Router.HttpError(409, "正在生成，請等它完成");
        }
        styles = new State(true, 0, 0, null, null);
        Thread.ofPlatform().daemon().name("Style-Generator").start(() -> {
            State end;
            try {
                end = new State(false, 0, 0, generate(), null);
            } catch (final Router.HttpError e) {
                end = new State(false, 0, 0, null, e.getMessage());
            } catch (final IOException | RuntimeException | Error e) {
                LOG.log(System.Logger.Level.ERROR, "[面板] 生成造型腳本失敗", e);
                end = new State(false, 0, 0, null, "生成失敗：" + e.getMessage());
            }
            styles = end;
        });
        return styles();
    }

    private static Map<String, Object> generate() throws IOException {
        final long start = System.nanoTime();
        final Path file = ScriptsApi.ROOT.resolve(ScriptsApi.CUSTOM).resolve(STYLES);
        if (!Files.isRegularFile(STYLES_TEMPLATE)) {
            throw new Router.HttpError(404, "找不到範本 " + STYLES_TEMPLATE);
        }
        final StyleLists lists = StyleLists.scan(new File(System.getProperty("net.sf.odinms.wzpath")), (done, total) -> {
            // Not for every single one of the 30,000 files
            if (done % 200 == 0) {
                styles = new State(true, done, total, null, null);
            }
        });
        if (StyleLists.count(lists.hairs()) == 0 || StyleLists.count(lists.faces()) == 0) {
            throw new Router.HttpError(400, "wz 的 Character.wz 裡沒有髮型或臉型，腳本沒有變更");
        }

        // Read only now: the scan takes a while, and the owner may have saved the script since
        final byte[] before = Files.isRegularFile(file) ? Files.readAllBytes(file) : null;
        final String old = before == null ? null : new String(before, Encodings.BIG5).replace("\r\n", "\n");
        final String fresh = lists.generate(Files.readString(STYLES_TEMPLATE), old);
        final boolean changed = !fresh.equals(old);
        Path backup = null;
        if (changed && before != null) {
            backup = BACKUP.resolve("造型-" + DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").format(LocalDateTime.now()) + ".js");
            Files.createDirectories(BACKUP);
            Files.write(backup, before);
        }
        if (changed) {
            ScriptsApi.write(ScriptsApi.CUSTOM, STYLES, Json.obj("content", fresh));
        }
        return Json.obj(
                "hairs", sizes(lists.hairs()),
                "faces", sizes(lists.faces()),
                "fewColors", lists.fewColors().size(),
                "unusable", lists.unusable(),
                "changed", changed,
                "backup", backup == null ? null : backup.toString().replace('\\', '/'),
                "ms", (System.nanoTime() - start) / 1_000_000L);
    }

    /** Men, women, both. */
    private static List<Integer> sizes(final List<List<Integer>> groups) {
        return groups.stream().map(List::size).toList();
    }
}
