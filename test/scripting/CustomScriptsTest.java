package scripting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CustomScriptsTest {

    private static final Path ROOT = Path.of("Libs/scripts/custom");
    /** "01_xxx/yyy", in the menu and in openCustom */
    private static final Pattern TARGET = Pattern.compile("\"(\\d\\d_[^\"/]+/[^\"/]+)\"");

    @Test
    @DisplayName("every script that another one opens exists")
    void targets() throws IOException {
        final List<String> missing = new ArrayList<>();
        int found = 0;
        final List<Path> files;
        try (Stream<Path> s = Files.walk(ROOT)) {
            files = s.filter(Files::isRegularFile).toList();
        }
        for (final Path file : files) {
            final Matcher m = TARGET.matcher(Files.readString(file, Charset.forName("BIG5")));
            while (m.find()) {
                found++;
                if (!Files.isRegularFile(ROOT.resolve(m.group(1) + ".js"))) {
                    missing.add(file + " -> " + m.group(1));
                }
            }
        }
        assertEquals(List.of(), missing);
        assertTrue(found > 7);
    }
}
