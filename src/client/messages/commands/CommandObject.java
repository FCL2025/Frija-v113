package client.messages.commands;

import client.MapleCharacter;
import client.MapleClient;
import constants.ServerConstants.CommandType;

/**
 * Represents a command given by a user
 *
 * @author Emilyx3
 */
public class CommandObject {

    /**
     * the command
     */
    private String command;
    /**
     * what {@link MapleCharacter#gm} level is required to use this command
     */
    private int gmLevelReq;
    /**
     * what gets done when this command is used
     */
    private CommandExecute exe;

    public CommandObject(String com, CommandExecute c, int gmLevel) {
        command = com;
        exe = c;
        gmLevelReq = gmLevel;
    }

    /**
     * Call this to apply this command to the specified {@link MapleClient} with
     * the specified arguments.
     *
     * @param c the MapleClient to apply this to
     * @param splitted the arguments
     * @return See {@link CommandExecute#execute}
     */
    public int execute(MapleClient c, String[] splitted) {
        return exe.execute(c, splitted);
    }

    /** 指令名稱，包含字首。 */
    public String getName() {
        return command;
    }

    /** 指令的說明；沒有時為 null。 */
    public CommandInfo getInfo() {
        return exe.getClass().getAnnotation(CommandInfo.class);
    }

    public CommandType getType() {
        return exe.getType();
    }

    /**
     * Returns the GMLevel needed to use this command.
     *
     * @return the required GM Level
     */
    public int getReqGMLevel() {
        return gmLevelReq;
    }
}
