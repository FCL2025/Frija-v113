package client.messages.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Reads the command classes without initialising them, like {@code CommandMatcherTest}. */
class CommandInfoTest {

    /** The order of {@code CommandProcessor}: for the same word, the last file wins. */
    private static final List<String> FILES = List.of("AdminItemCommands", "AdminMapCommands", "AdminPlayerCommands",
            "AdminServerCommands", "AdminDebugCommands", "GMCommand", "InternCommand");

    @Test
    @DisplayName("every GM command that can be used has a description for the panel")
    void everyCommandIsDescribed() throws ClassNotFoundException {
        final Map<String, Class<?>> commands = new TreeMap<>();
        for (final String file : FILES) {
            final Class<?> owner = Class.forName("client.messages.commands." + file, false,
                    CommandInfoTest.class.getClassLoader());
            for (final Class<?> command : owner.getDeclaredClasses()) {
                if (CommandExecute.class.isAssignableFrom(command) && !Modifier.isAbstract(command.getModifiers())) {
                    commands.put(command.getSimpleName().toLowerCase(), command);
                }
            }
        }
        assertTrue(commands.size() > 100, "found only " + commands.size());

        final TreeSet<String> missing = new TreeSet<>();
        commands.forEach((word, command) -> {
            final CommandInfo info = command.getAnnotation(CommandInfo.class);
            if (info == null || info.value().isBlank()) {
                missing.add(word);
            }
        });
        assertEquals(new TreeSet<>(), missing, "add @CommandInfo to these commands");
    }
}
