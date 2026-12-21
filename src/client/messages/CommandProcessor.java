/*
 This file is part of the OdinMS Maple Story Server
 Copyright (C) 2008 ~ 2010 Patrick Huy <patrick.huy@frz.cc> 
 Matthias Butz <matze@odinms.de>
 Jan Christian Meyer <vimes@odinms.de>

 This program is free software: you can redistribute it and/or modify
 it under the terms of the GNU Affero General Public License version 3
 as published by the Free Software Foundation. You may not use, modify
 or distribute this program under any other version of the
 GNU Affero General Public License.

 This program is distributed in the hope that it will be useful,
 but WITHOUT ANY WARRANTY; without even the implied warranty of
 MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 GNU Affero General Public License for more details.

 You should have received a copy of the GNU Affero General Public License
 along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package client.messages;

import java.util.ArrayList;
import client.MapleCharacter;
import client.MapleClient;
import client.messages.commands.CommandExecute;
import client.messages.commands.CommandObject;
import client.messages.commands.AdminDebugCommands;
import client.messages.commands.AdminItemCommands;
import client.messages.commands.AdminMapCommands;
import client.messages.commands.AdminPlayerCommands;
import client.messages.commands.AdminServerCommands;
import client.messages.commands.PlayerCommand;
import client.messages.commands.GMCommand;
import client.messages.commands.InternCommand;
import constants.ServerConstants.CommandType;
import constants.ServerConstants.PlayerGMRank;
import database.DatabaseConnection;
import java.lang.reflect.Modifier;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import tools.FileoutputUtil;

public class CommandProcessor {

    private static final System.Logger LOG = System.getLogger(CommandProcessor.class.getName());

    private final static HashMap<String, CommandObject> commands = new HashMap<>();
    private final static HashMap<Integer, ArrayList<String>> commandList = new HashMap<>();

    static {

        Class<?>[] CommandFiles = {
            PlayerCommand.class,
            AdminItemCommands.class, AdminMapCommands.class, AdminPlayerCommands.class,
            AdminServerCommands.class, AdminDebugCommands.class,
            GMCommand.class, InternCommand.class
        };

        for (Class<?> clasz : CommandFiles) {
            try {
                PlayerGMRank rankNeeded = (PlayerGMRank) clasz.getMethod("getPlayerLevelRequired", new Class<?>[]{}).invoke(null, (Object[]) null);
                Class<?>[] a = clasz.getDeclaredClasses();
                ArrayList<String> cL = new ArrayList<>();
                for (Class<?> c : a) {
                    try {
                        if (!Modifier.isAbstract(c.getModifiers()) && !c.isSynthetic()) {
                            Object o = c.getDeclaredConstructor().newInstance();
                            boolean enabled;
                            try {
                                enabled = c.getDeclaredField("enabled").getBoolean(c.getDeclaredField("enabled"));
                            } catch (NoSuchFieldException ex) {
                                enabled = true; //Enable all coded commands by default.
                            }
                            if (o instanceof CommandExecute && enabled) {
                                cL.add(rankNeeded.getCommandPrefix() + c.getSimpleName().toLowerCase());
                                commands.put(rankNeeded.getCommandPrefix() + c.getSimpleName().toLowerCase(), new CommandObject(rankNeeded.getCommandPrefix() + c.getSimpleName().toLowerCase(), (CommandExecute) o, rankNeeded.getLevel()));
                            }
                        }
                    } catch (Exception ex) {
                        // ERROR: this one command class is skipped, so the
                        // command word it would have registered does not exist.
                        LOG.log(System.Logger.Level.ERROR, "指令註冊失敗，略過 " + c.getName(), ex);
                        FileoutputUtil.outputFileError(FileoutputUtil.ScriptEx_Log, ex);
                    }
                }
                // 一個權限等級可以由多個檔案提供指令（ADMIN 就分成五個檔），所以這裡
                // 必須把 cL 併進該等級既有的清單，不能整份覆寫：舊寫法會讓後面的檔案
                // 蓋掉前面檔案已經登記好的指令名稱，commandList 只剩最後一個檔案的。
                ArrayList<String> rankList = commandList.get(rankNeeded.getLevel());
                if (rankList == null) {
                    rankList = new ArrayList<>();
                    commandList.put(rankNeeded.getLevel(), rankList);
                }
                rankList.addAll(cL);
                Collections.sort(rankList);
            } catch (Exception ex) {
                // ERROR: the whole command file is skipped - every command word
                // it holds is missing for the rest of the run.
                LOG.log(System.Logger.Level.ERROR, "指令檔載入失敗，略過 " + clasz.getName(), ex);
                FileoutputUtil.outputFileError(FileoutputUtil.ScriptEx_Log, ex);
            }
        }
    }

    /** 所有實際生效的指令。登記只發生在 static 初始化，之後不會再變動，所以任何執行緒都能讀。 */
    public static Collection<CommandObject> getCommands() {
        return Collections.unmodifiableCollection(commands.values());
    }

    /** 指令（包含字首）是否必須打對才會執行。 */
    public static boolean isExactOnly(String command) {
        return CommandMatcher.EXACT_ONLY.contains(command.substring(1));
    }

    private static void sendDisplayMessage(MapleClient c, String msg, CommandType type) {
        if (c.getPlayer() == null) {
            return;
        }
        switch (type) {
            case NORMAL:
                c.getPlayer().dropMessage(6, msg);
                break;
            case TRADE:
                c.getPlayer().dropMessage(-2, "錯誤 : " + msg);
                break;
        }

    }

    /**
     * 找出輸入的指令。沒打完整或打錯字時由 {@link CommandMatcher} 判斷，並把
     * {@code splitted[0]} 換成正確的名稱，因為有些指令會讀它。只在玩家有權限的
     * 指令裡找，所以不會洩漏其他等級的指令名稱。
     *
     * @return 要執行的指令；找不到時為 null，訊息已經送出
     */
    private static CommandObject findCommand(MapleClient c, String[] splitted, CommandType type, String notFound) {
        final CommandObject exact = commands.get(splitted[0]);
        if (exact != null && exact.getType() == type) {
            return exact;
        }
        final ArrayList<String> available = new ArrayList<>();
        if (exact == null) {
            for (Map.Entry<String, CommandObject> entry : commands.entrySet()) {
                final CommandObject co = entry.getValue();
                if (co.getType() == type && c.getPlayer().getGMLevel() >= co.getReqGMLevel()) {
                    available.add(entry.getKey());
                }
            }
        }
        final CommandMatcher.Match match = CommandMatcher.find(splitted[0], available);
        if (match.command() != null) {
            sendDisplayMessage(c, "已自動辨識為 " + match.command(), type);
            splitted[0] = match.command();
            return commands.get(match.command());
        }
        sendDisplayMessage(c, match.suggestions().isEmpty() ? notFound
                : "沒有這個指令，你是不是要輸入：" + String.join("、", match.suggestions()), type);
        return null;
    }

    public static boolean processCommand(MapleClient c, String line, CommandType type) {
        if (line.charAt(0) == PlayerGMRank.NORMAL.getCommandPrefix()) {
            String[] splitted = line.split(" ");
            splitted[0] = splitted[0].toLowerCase();

            CommandObject co = findCommand(c, splitted, type, "沒有這個指令,可以使用 @幫助/@help 來查看指令.");
            if (co == null) {
                return true;
            }
            try {
                int ret = co.execute(c, splitted); //Don't really care about the return value. ;D
            } catch (Exception e) {
                sendDisplayMessage(c, "有錯誤.", type);
                if (c.getPlayer().isGM()) {
                    sendDisplayMessage(c, "錯誤: " + e, type);
                }
            }
            return true;
        }

        if (c.getPlayer().getGMLevel() > PlayerGMRank.NORMAL.getLevel()) {
            if (line.charAt(0) == PlayerGMRank.GM.getCommandPrefix() || line.charAt(0) == PlayerGMRank.ADMIN.getCommandPrefix() || line.charAt(0) == PlayerGMRank.INTERN.getCommandPrefix()) { //Redundant for now, but in case we change symbols later. This will become extensible.
                String[] splitted = line.split(" ");
                splitted[0] = splitted[0].toLowerCase();

                if (line.charAt(0) == '!') { //GM Commands
                    CommandObject co = findCommand(c, splitted, type, "沒有這個指令.");
                    if (co == null) {
                        return true;
                    }
                    if (c.getPlayer().getGMLevel() >= co.getReqGMLevel()) {
                        int ret = co.execute(c, splitted);
                        if (ret > 0 && c.getPlayer() != null) { //incase d/c after command or something
                            // 記錄實際執行的指令，不是打錯的那個字
                            final String executed = String.join(" ", splitted);
                            logGMCommandToDB(c.getPlayer(), executed);
                            LOG.log(System.Logger.Level.INFO, "[ " + c.getPlayer().getName() + " ] 使用了指令: " + executed);
                        }
                    } else {
                        sendDisplayMessage(c, "你沒有權限可以使用指令.", type);
                    }
                    return true;
                }
            }
        }
        return false;
    }

    private static void logGMCommandToDB(MapleCharacter player, String command) {
        // The old finally block called ps.close() unconditionally, so a failure
        // in prepareStatement itself threw a NullPointerException out of the
        // finally and replaced the SQLException that caused it.
        try (Connection con = DatabaseConnection.getConnection();
                PreparedStatement ps = con.prepareStatement("INSERT INTO gmlog (cid, command, mapid) VALUES (?, ?, ?)")) {
            ps.setInt(1, player.getId());
            ps.setString(2, command);
            ps.setInt(3, player.getMap().getId());
            ps.executeUpdate();
        } catch (SQLException ex) {
            FileoutputUtil.outputFileError(FileoutputUtil.PacketEx_Log, ex);
            // ERROR: the gmlog row was not written, so this command's audit
            // trail is gone. Kept after outputFileError, as it was.
            LOG.log(System.Logger.Level.ERROR, "寫入 gmlog 失敗：" + command, ex);
        }
    }
}
