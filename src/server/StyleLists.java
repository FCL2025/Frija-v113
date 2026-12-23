package server;

import constants.ItemConstants;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntUnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import provider.WzXML.XMLWZFile;

/**
 * The hairs and faces in {@code Character.wz} and its numbered parts, and the
 * lists of them in the script {@code custom/07_造型/造型.js}.
 *
 * <p>A style is named by the code of its first color: the last digit of a hair
 * and the hundreds digit of a face are the color.
 *
 * @param hairs men, women, both
 * @param faces men, women, both
 * @param fewColors the colors of the styles that don't have all of 0 to 7
 * @param unusable styles without any usable file
 */
public record StyleLists(List<List<Integer>> hairs, List<List<Integer>> faces,
        Map<Integer, List<Integer>> fewColors, int unusable) {

    /** The variables of the script that {@link #fill} writes. */
    private static final List<String> VARIABLES = List.of("hairs", "faces", "fewColors");
    private static final Pattern FILE = Pattern.compile("0*([1-9][0-9]{4})\\.img\\.xml");
    private static final List<Integer> ALL_COLORS = List.of(0, 1, 2, 3, 4, 5, 6, 7);
    /** Files read at once, for the antivirus. See {@link scripting.ScriptEncodingCheck}. */
    private static final int READERS = 8;
    private static final int PER_LINE = 10;

    /** Told how many files are done, and of how many. */
    @FunctionalInterface
    public interface Progress {

        void update(int done, int total);
    }

    /** @param wz the directory with {@code Character.wz} */
    public static StyleLists scan(final File wz, final Progress progress) throws IOException {
        final File character = new File(wz, "Character.wz");
        final Map<Integer, File> hairFiles = files(character, "Hair", false);
        final Map<Integer, File> faceFiles = files(character, "Face", true);

        final List<Map.Entry<Integer, File>> all = new ArrayList<>(hairFiles.entrySet());
        all.addAll(faceFiles.entrySet());
        final TreeSet<Integer> usable = usable(all, progress);

        final Map<Integer, List<Integer>> fewColors = new TreeMap<>();
        final int[] unusable = new int[1];
        final List<List<Integer>> hairs = group(hairFiles, usable, fewColors, unusable, id -> id / 10 * 10,
                id -> id % 10, StyleLists::hairGender);
        final List<List<Integer>> faces = group(faceFiles, usable, fewColors, unusable, id -> id / 1000 * 1000 + id % 100,
                id -> id / 100 % 10, StyleLists::faceGender);
        return new StyleLists(hairs, faces, fewColors, unusable[0]);
    }

    /** By id. The part with the highest number wins, like in the client. */
    private static Map<Integer, File> files(final File character, final String directory, final boolean faces) {
        final Map<Integer, File> out = new TreeMap<>();
        for (final File part : XMLWZFile.parts(character)) {
            final String[] names = new File(part, directory).list();
            if (names == null) {
                continue;
            }
            for (final String name : names) {
                final Matcher m = FILE.matcher(name);
                if (!m.matches()) {
                    continue;
                }
                final int id = Integer.parseInt(m.group(1));
                // The client looks for a style in the directory that belongs to its id
                if (faces ? ItemConstants.isFace(id) : isHair(id)) {
                    out.putIfAbsent(id, new File(new File(part, directory), name));
                }
            }
        }
        return out;
    }

    private static boolean isHair(final int id) {
        final int kind = id / 10000;
        return kind == 3 || kind == 4 || kind == 6 || kind == 7;
    }

    private static TreeSet<Integer> usable(final List<Map.Entry<Integer, File>> files, final Progress progress)
            throws IOException {
        final TreeSet<Integer> out = new TreeSet<>();
        final AtomicInteger next = new AtomicInteger();
        final AtomicInteger done = new AtomicInteger();
        final AtomicBoolean failed = new AtomicBoolean();
        final List<Thread> readers = new ArrayList<>();
        progress.update(0, files.size());
        for (int i = 0; i < READERS; i++) {
            readers.add(Thread.ofPlatform().daemon().name("Style-Reader-" + i).start(() -> {
                // Not documented as thread-safe
                final XMLInputFactory xml = XMLInputFactory.newInstance();
                xml.setProperty(XMLInputFactory.SUPPORT_DTD, false);
                try {
                    for (int n = next.getAndIncrement(); n < files.size() && !failed.get(); n = next.getAndIncrement()) {
                        if (hasPicture(xml, files.get(n).getValue())) {
                            synchronized (out) {
                                out.add(files.get(n).getKey());
                            }
                        }
                        progress.update(done.incrementAndGet(), files.size());
                    }
                } catch (final RuntimeException | Error e) {
                    failed.set(true);
                    throw e;
                }
            }));
        }
        try {
            for (final Thread reader : readers) {
                reader.join();
            }
        } catch (final InterruptedException e) {
            failed.set(true);
            Thread.currentThread().interrupt();
            throw new IOException("讀取造型時被中斷", e);
        }
        if (failed.get()) {
            throw new IOException("讀取造型時發生錯誤，請看伺服器的日誌");
        }
        return out;
    }

    /**
     * Whether the image has {@code default} at its top level. The client counts
     * it as missing otherwise; some converted faces have it inside of
     * {@code info}. A damaged file is no picture either.
     */
    private static boolean hasPicture(final XMLInputFactory xml, final File file) {
        try (InputStream in = Files.newInputStream(file.toPath())) {
            final XMLStreamReader r = xml.createXMLStreamReader(in);
            try {
                int depth = 0;
                boolean inDefault = false;
                while (r.hasNext()) {
                    switch (r.next()) {
                        case XMLStreamConstants.START_ELEMENT -> {
                            depth++;
                            if (inDefault) {
                                return true;
                            }
                            inDefault = depth == 2 && "default".equals(r.getAttributeValue(null, "name"));
                        }
                        case XMLStreamConstants.END_ELEMENT -> {
                            depth--;
                            if (inDefault) {
                                return false; // empty
                            }
                        }
                        default -> {
                        }
                    }
                }
            } finally {
                r.close();
            }
        } catch (final IOException | XMLStreamException e) {
            return false;
        }
        return false;
    }

    private static List<List<Integer>> group(final Map<Integer, File> files, final TreeSet<Integer> usable,
            final Map<Integer, List<Integer>> fewColors, final int[] unusable,
            final IntUnaryOperator baseOf, final IntUnaryOperator colorOf,
            final IntUnaryOperator genderOf) {
        final Map<Integer, List<Integer>> colors = new TreeMap<>();
        for (final int id : files.keySet()) {
            final List<Integer> of = colors.computeIfAbsent(baseOf.applyAsInt(id), k -> new ArrayList<>());
            if (usable.contains(id)) {
                of.add(colorOf.applyAsInt(id));
            }
        }
        final List<List<Integer>> out = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        colors.forEach((base, of) -> {
            if (of.isEmpty()) {
                unusable[0]++;
                return;
            }
            out.get(genderOf.applyAsInt(base)).add(base);
            if (!of.containsAll(ALL_COLORS)) {
                fewColors.put(base, List.copyOf(of));
            }
        });
        return out;
    }

    /**
     * WZ doesn't say for whom a style is, only its thousands do. Found by the
     * names of the styles ("(男)", "少女") in {@code String.wz}.
     */
    static int hairGender(final int id) {
        return switch (id / 1000) {
            case 30, 33, 35, 36, 40, 43, 45, 46, 60, 63, 65, 66, 70 -> 0;
            case 31, 34, 37, 38, 41, 44, 47, 48, 61, 64, 67, 68, 71 -> 1;
            default -> 2;
        };
    }

    /**
     * Like {@link #hairGender}, but the last digit means something else in
     * every ten thousand: 27 is for women and 57 for men.
     */
    static int faceGender(final int id) {
        return switch (id / 1000) {
            case 20, 23, 25, 28, 50, 53, 56, 57 -> 0;
            case 21, 24, 26, 27, 51, 54, 55, 58 -> 1;
            default -> 2;
        };
    }

    public static int count(final List<List<Integer>> groups) {
        return groups.stream().mapToInt(List::size).sum();
    }

    /**
     * The template with these lists, and with the settings of the script it is
     * going to replace.
     *
     * @param old null if there is none
     */
    public String generate(final String template, final String old) {
        String out = fill(template.replace("\r\n", "\n"));
        if (old != null) {
            out = keep("cost", out, old);
            // 20 was the default of the first version, which made 55 groups out of 1,099 hairs
            if (!"20".equals(setting("PER_GROUP", old))) {
                out = keep("PER_GROUP", out, old);
            }
        }
        return out;
    }

    private static Matcher settingMatcher(final String name, final String script) {
        return Pattern.compile("^var " + name + " = ([0-9]+);", Pattern.MULTILINE).matcher(script);
    }

    private static String setting(final String name, final String script) {
        final Matcher m = settingMatcher(name, script);
        return m.find() ? m.group(1) : null;
    }

    private static String keep(final String name, final String script, final String old) {
        final String value = setting(name, old);
        return value == null ? script : settingMatcher(name, script).replaceFirst("var " + name + " = " + value + ";");
    }

    private String fill(final String template) {
        String out = template;
        for (final String name : VARIABLES) {
            // On one line, or up to the first line that starts with the closing bracket
            final Matcher m = Pattern.compile("^var " + name + " = (?:[\\[{][^\\n]*[\\]}];|[\\[{][^\\n]*\\n(?s:.*?)^[\\]}];)",
                    Pattern.MULTILINE).matcher(out);
            if (!m.find()) {
                throw new IllegalArgumentException("範本裡沒有 var " + name);
            }
            final String value = switch (name) {
                case "hairs" -> groups(hairs);
                case "faces" -> groups(faces);
                default -> colors();
            };
            out = out.substring(0, m.start()) + "var " + name + " = " + value + ";" + out.substring(m.end());
        }
        return out;
    }

    private static String groups(final List<List<Integer>> groups) {
        return groups.stream().map(ids -> ids.isEmpty() ? "\t[]"
                : "\t[\n" + lines(ids.stream().map(String::valueOf).toList(), "\t\t") + "\n\t]")
                .collect(Collectors.joining(",\n", "[\n", "\n]"));
    }

    private String colors() {
        return fewColors.isEmpty() ? "{}" : "{\n" + lines(fewColors.entrySet().stream()
                .map(e -> e.getKey() + ": " + e.getValue()).toList(), "\t") + "\n}";
    }

    private static String lines(final List<String> values, final String indent) {
        final List<String> lines = new ArrayList<>();
        for (int i = 0; i < values.size(); i += PER_LINE) {
            lines.add(indent + String.join(", ", values.subList(i, Math.min(i + PER_LINE, values.size()))));
        }
        return String.join(",\n", lines);
    }
}
