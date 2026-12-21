package server.panel;

import client.messages.CommandProcessor;
import client.messages.commands.CommandInfo;
import client.messages.commands.CommandObject;
import constants.ServerConstants.PlayerGMRank;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * The GM command reference. It lists what {@link CommandProcessor} really
 * registered, so a command that is disabled or replaced by another file never
 * shows up with the wrong text. Read-only: commands can't be run from here.
 */
final class CommandsApi {

    private CommandsApi() {
    }

    static void register(final Router r) {
        r.get("/api/commands", req -> commands());
    }

    /** Grouped by category in the order of the enum, then the lowest GM level first. */
    private static List<Map<String, Object>> commands() {
        final List<CommandObject> all = new ArrayList<>();
        for (final CommandObject command : CommandProcessor.getCommands()) {
            if (command.getReqGMLevel() > PlayerGMRank.NORMAL.getLevel() && command.getInfo() != null) {
                all.add(command);
            }
        }
        all.sort(Comparator.comparing((CommandObject command) -> command.getInfo().category())
                .thenComparingInt(CommandObject::getReqGMLevel)
                .thenComparing(CommandObject::getName));

        final List<Map<String, Object>> out = new ArrayList<>(all.size());
        for (final CommandObject command : all) {
            final CommandInfo info = command.getInfo();
            out.add(Json.obj(
                    "name", command.getName(),
                    "args", info.args(),
                    "description", info.value(),
                    "category", info.category().getLabel(),
                    "gmLevel", command.getReqGMLevel(),
                    "exactOnly", CommandProcessor.isExactOnly(command.getName())));
        }
        return out;
    }
}
