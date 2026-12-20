package client.messages;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Runs against the real command words, so a new command that makes one of these
 * inputs ambiguous shows up here. The command classes are loaded without being
 * initialised: their static initialisers may reach the database.
 */
class CommandMatcherTest {

    private static final Set<String> COMMANDS = new TreeSet<>();

    @BeforeAll
    static void readCommandWords() throws ClassNotFoundException {
        for (final String file : List.of("PlayerCommand", "InternCommand", "GMCommand", "AdminItemCommands",
                "AdminMapCommands", "AdminPlayerCommands", "AdminServerCommands", "AdminDebugCommands")) {
            final Class<?> owner = Class.forName("client.messages.commands." + file, false,
                    CommandMatcherTest.class.getClassLoader());
            for (final Class<?> command : owner.getDeclaredClasses()) {
                if (!Modifier.isAbstract(command.getModifiers()) && !command.isSynthetic()) {
                    COMMANDS.add((file.equals("PlayerCommand") ? "@" : "!") + command.getSimpleName().toLowerCase());
                }
            }
        }
    }

    private static void assertRuns(String expected, String typed) {
        assertEquals(expected, CommandMatcher.find(typed, COMMANDS).command(), typed);
    }

    private static void assertSuggests(String typed, String... expected) {
        final CommandMatcher.Match match = CommandMatcher.find(typed, COMMANDS);
        assertNull(match.command(), typed);
        assertEquals(List.of(expected), match.suggestions(), typed);
    }

    @Test
    @DisplayName("an unfinished command is completed")
    void unfinished() {
        assertRuns("!clearskills", "!clearskill");
        assertRuns("!clearskills", "!clearsk");
        assertRuns("!發點數", "!發點");
        assertRuns("@dropcash", "@drop");
    }

    @Test
    @DisplayName("the command that starts all the others wins")
    void shortestCompletion() {
        assertRuns("!maxskills", "!maxskill");
        assertRuns("!maxskillsbyjob", "!maxskillsby");
        assertRuns("!warp", "!war");
    }

    @Test
    @DisplayName("typos are corrected")
    void typos() {
        assertRuns("!maxskillsbyjob", "!maxskillsbyjbo");
        assertRuns("!maxskillsbyjob", "!maxskillsyjob");
        assertRuns("!clearskills", "!claerskils");
        assertRuns("!item", "!itm");
        assertRuns("!mesos", "!meso");
        assertRuns("!發點數", "!發典數");
    }

    @Test
    @DisplayName("more than one answer is only suggested")
    void ambiguous() {
        assertSuggests("!clear", "!clearinv", "!clearskills", "!clearsquads");
        assertSuggests("!maxskilsby", "!maxskillsbyjob", "!maxskillsbyjob2");
        assertEquals(10, CommandMatcher.find("!s", COMMANDS).suggestions().size());
    }

    @Test
    @DisplayName("a harmful command is never run from a guess")
    void exactOnly() {
        assertSuggests("!bam", "!ban");
        assertSuggests("!clearin", "!clearinv");
        assertSuggests("!shutdowntim", "!shutdowntime");
        assertSuggests("@清除", "@清除道具");
        for (final String word : CommandMatcher.EXACT_ONLY) {
            assertTrue(COMMANDS.contains("!" + word) || COMMANDS.contains("@" + word), word);
        }
    }

    @Test
    @DisplayName("anything else matches nothing")
    void unknown() {
        assertSuggests("!");
        assertSuggests("!!!");
        assertSuggests("!zzzzzz");
        assertSuggests("@clearskill");
    }
}
