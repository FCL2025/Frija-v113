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
package handling.login.handler;

import java.time.Instant;
import java.util.List;

import client.inventory.IItem;
import client.inventory.Item;
import client.MapleClient;
import client.MapleCharacter;
import client.MapleCharacterUtil;
import client.inventory.MapleInventory;
import client.inventory.MapleInventoryType;
import handling.channel.ChannelServer;
import handling.login.LoginInformationProvider;
import handling.login.LoginServer;
import handling.login.LoginWorker;
import server.MapleItemInformationProvider;
import server.quest.MapleQuest;
import server.ServerProperties;
import tools.packet.ChatPacket;
import tools.packet.LoginPacket;
import tools.packet.ServerPacket;
import tools.KoreanDateUtil;
import tools.data.input.SeekableLittleEndianAccessor;

public class CharLoginHandler {

    private static final boolean loginFailCount(final MapleClient c) {
        c.loginAttempt++;
        if (c.loginAttempt > 5) {
            return true;
        }
        return false;
    }

    public static final void welcome(final MapleClient c) {
        // 保留作為紀錄：這個進場招呼原本會送一則公告，被關掉之後整個方法就是空的。
        // PacketHandlerRegistry 仍然把 HELLO / HELLO_CHANNEL 導到這裡，所以方法本身不能刪。
       // c.send(ChatPacket.serverNotice(1, "歡迎來到尻尻谷"));
    }

    public static final void login(final SeekableLittleEndianAccessor slea, final MapleClient c) {
        final String login = slea.readMapleAsciiString();
        final String pwd = slea.readMapleAsciiString();

        c.setAccountName(login);
        final boolean ipBan = c.hasBannedIP();
        final boolean macBan = c.hasBannedMac();

        int loginok = 0;
        if (Boolean.parseBoolean(ServerProperties.getProperty("tms.AutoRegister"))) {

            if (!AutoRegister.getAccountExists(login) && (!c.hasBannedIP() || !c.hasBannedMac())) {
                if (pwd.equalsIgnoreCase("disconnect") || pwd.equalsIgnoreCase("fixme")) {
                    c.send(ChatPacket.serverNotice(1, "This password is invalid."));
                    c.send(LoginPacket.getLoginFailed(1)); //Shows no message, used for unstuck the login button
                    return;
                }
                // The result is intentionally dropped: nothing is sent to the client
                // here either way. It falls through to c.login below, which logs the
                // player straight in on the account just created, or answers "no such
                // account" if the insert did not happen - which is also what the
                // per-IP limit in createAccount is supposed to look like from here.
                AutoRegister.createAccount(login, pwd, c.getSession().getRemoteAddress().toString());
            }
        }

        loginok = c.login(login, pwd, ipBan || macBan);
        final Instant tempbannedTill = c.getTempBanTime();

        if (loginok == 0 && (ipBan || macBan) && !c.isGm()) {
            loginok = 3;
            if (macBan) {
                // this is only an ipban o.O" - maybe we should refactor this a bit so it's more readable
                MapleCharacter.ban(c.getSession().getRemoteAddress().toString().split(":")[0], "Enforcing account ban, account " + login, false, 4, false);
            }
        }
        if (loginok != 0) {
            if (!loginFailCount(c)) {
                c.send(LoginPacket.getLoginFailed(loginok));
            }
        } else if (!tempbannedTill.equals(Instant.EPOCH)) {
            if (!loginFailCount(c)) {
                c.send(LoginPacket.getTempBan(KoreanDateUtil.getTempBanTimestamp(tempbannedTill.toEpochMilli()), c.getBanReason()));
            }
        } else {
            c.loginAttempt = 0;
            LoginWorker.registerClient(c);
        }
    }

    public static final void setGenderRequest(final SeekableLittleEndianAccessor slea, final MapleClient c) {
        String username = slea.readMapleAsciiString();
        String password = slea.readMapleAsciiString();
        if (c.getAccountName().equals(username) && c.getSecondPassword() == null) {
            c.setGender(slea.readByte());
            c.setSecondPassword(password);
            c.updateSecondPassword();
            c.updateGender();
            c.send(LoginPacket.getGenderChanged(c));
            c.updateLoginState(MapleClient.LOGIN_NOTLOGGEDIN, c.getSessionIPAddress());
        } else {
            c.getSession().close();
            return;
        }
    }

    public static final void serverListRequest(final MapleClient c) {
        c.send(LoginPacket.getServerList(0, LoginServer.getServerName(), LoginServer.getLoad()));
        c.send(LoginPacket.getEndOfServerList());
    }

    public static final void serverStatusRequest(final MapleClient c) {
        // 0 = Select world normally
        // 1 = "Since there are many users, you may encounter some..."
        // 2 = "The concurrent users in this world have reached the max"
        final int numPlayer = LoginServer.getUsersOn();
        final int userLimit = LoginServer.getUserLimit();
        if (numPlayer >= userLimit) {
            c.send(LoginPacket.getServerStatus(2));
        } else if (numPlayer * 2 >= userLimit) {
            c.send(LoginPacket.getServerStatus(1));
        } else {
            c.send(LoginPacket.getServerStatus(0));
        }
    }

    public static final void charlistRequest(final SeekableLittleEndianAccessor slea, final MapleClient c) {
        slea.readByte();
        final int server = slea.readByte();
        final int channel = slea.readByte() + 1;

        c.setWorld(server);
        c.setChannel(channel);

        final List<MapleCharacter> chars = c.loadCharacters(server);
        if (chars != null) {
            c.send(LoginPacket.getCharList(c.getSecondPassword() != null, chars, c.getCharacterSlots()));
        } else {
            c.getSession().close();
        }
    }

    public static final void checkCharName(final String name, final MapleClient c) {
        c.send(LoginPacket.charNameResponse(name,
                !MapleCharacterUtil.canCreateChar(name) || LoginInformationProvider.getInstance().isForbiddenName(name)));
    }

    public static final void createChar(final SeekableLittleEndianAccessor slea, final MapleClient c) {
        final String name = slea.readMapleAsciiString();
        final int JobType = slea.readInt(); // 1 = Adventurer, 0 = Cygnus, 2 = Aran
        /*
        if (JobType == 0 || JobType == 2) {
            c.send(ChatPacket.serverNotice(1, "只能創冒險家喔"));
            return;
        }*/
        final short db = 0; //whether dual blade = 1 or adventurer = 0
        final int face = slea.readInt();
        final int hair = slea.readInt();
        final int hairColor = 0;
        final byte skinColor = 0;
        final int top = slea.readInt();
        final int bottom = slea.readInt();
        final int shoes = slea.readInt();
        final int weapon = slea.readInt();

        final byte gender = c.getGender();

        if (gender == 0) {
            if (face != 20100 && face != 20401 && face != 20402) {
                return;
            }
            if (hair != 30030 && hair != 30027 && hair != 30000) {
                return;
            }
            if (top != 1040002 && top != 1040006 && top != 1040010 && top!= 1042167) {
                return;
            }
            if (bottom != 1060002 && bottom != 1060006 && bottom != 1062115) {
                return;
            }
        } else if (gender == 1) {
            if (face != 21002 && face != 21700 && face != 21201) {
                return;
            }
            if (hair != 31002 && hair != 31047 && hair != 31057) {
                return;
            }
            if (top != 1041002 && top != 1041006 && top != 1041010 && top != 1041011 && top!= 1042167) {
                return;
            }
            if (bottom != 1061002 && bottom != 1061008 && bottom != 1062115) {
                return;
            }
        } else {
            return;
        }
        if (shoes != 1072001 && shoes != 1072005 && shoes != 1072037 && shoes != 1072038 && shoes != 1072383) {
            return;
        }
        if (weapon != 1302000 && weapon != 1322005 && weapon != 1312004 && weapon != 1442079 ) {
            return;
        }

        MapleCharacter newchar = MapleCharacter.getDefault(c, JobType);
        newchar.setWorld((byte) c.getWorld());
        newchar.setFace(face);
        newchar.setHair(hair + hairColor);
        newchar.setGender(gender);
        newchar.setName(name);
        newchar.setSkinColor(skinColor);

        MapleInventory equip = newchar.getInventory(MapleInventoryType.EQUIPPED);
        final MapleItemInformationProvider li = MapleItemInformationProvider.getInstance();

        IItem item = li.getEquipById(top);
        item.setPosition((byte) -5);
        equip.addFromDB(item);

        item = li.getEquipById(bottom);
        item.setPosition((byte) -6);
        equip.addFromDB(item);

        item = li.getEquipById(shoes);
        item.setPosition((byte) -7);
        equip.addFromDB(item);

        item = li.getEquipById(weapon);
        item.setPosition((byte) -11);
        equip.addFromDB(item);

        //blue/red pots
        switch (JobType) {
            case 0: // Cygnus
                newchar.setQuestAdd(MapleQuest.getInstance(20022), (byte) 1, "1");
                newchar.setQuestAdd(MapleQuest.getInstance(20010), (byte) 1, null); //>_>_>_> ugh

                newchar.setQuestAdd(MapleQuest.getInstance(20000), (byte) 1, null); //>_>_>_> ugh
                newchar.setQuestAdd(MapleQuest.getInstance(20015), (byte) 1, null); //>_>_>_> ugh
                newchar.setQuestAdd(MapleQuest.getInstance(20020), (byte) 1, null); //>_>_>_> ugh

                newchar.getInventory(MapleInventoryType.ETC).addItem(new Item(4161047, (byte) 0, (short) 1, (byte) 0));
                break;
            case 1: // Adventurer
                newchar.getInventory(MapleInventoryType.ETC).addItem(new Item(4161001, (byte) 0, (short) 1, (byte) 0));
                break;
            case 2: // Aran
                newchar.getInventory(MapleInventoryType.ETC).addItem(new Item(4161048, (byte) 0, (short) 1, (byte) 0));
                break;
            case 3: //Evan
                newchar.getInventory(MapleInventoryType.ETC).addItem(new Item(4161052, (byte) 0, (short) 1, (byte) 0));
                break;
        }

        if (MapleCharacterUtil.canCreateChar(name) && !LoginInformationProvider.getInstance().isForbiddenName(name)) {
            MapleCharacter.saveNewCharToDB(newchar, JobType, JobType == 1 && db == 0);
            c.send(LoginPacket.addNewCharEntry(newchar, true));
            c.createdChar(newchar.getId());
        } else {
            c.send(LoginPacket.addNewCharEntry(newchar, false));
        }
    }

    public static final void deleteChar(final SeekableLittleEndianAccessor slea, final MapleClient c) {
        slea.readByte();
        String Secondpw_Client = null;
        // 保留作為紀錄：其他版本這裡先讀一個 byte 判斷有沒有二次密碼，後面還多一個字串；
        // v113 一律直接讀字串。陷阱：這三行裡有 slea.readByte() 與 slea.readMapleAsciiString()，
        // 直接取消註解會改變讀取位置，底下的 Character_ID 就會讀錯。
//        if (slea.readByte() > 0) { // Specific if user have second password or not
        Secondpw_Client = slea.readMapleAsciiString();
//        }
//        slea.readMapleAsciiString();
        final int Character_ID = slea.readInt();

        if (!c.login_Auth(Character_ID)) {
            c.send(LoginPacket.secondPwError((byte) 0x14));
            return; // Attempting to delete other character
        }
        byte state = 0;

        if (c.getSecondPassword() != null) { // On the server, there's a second password
            if (Secondpw_Client == null) { // Client's hacking
                c.getSession().close();
                return;
            } else {
                if (!c.checkSecondPassword(Secondpw_Client)) { // Wrong Password
                    // 保留作為紀錄：二次密碼錯誤原本回 12，本服改回 16，兩者是不同的客戶端訊息。
                    //state = 12;
                    state = 16;
                }
            }
        }
        // TODO, implement 13 digit Asiasoft passport too.

        if (state == 0) {
            state = (byte) c.deleteCharacter(Character_ID);
        }
        c.send(LoginPacket.deleteCharResponse(Character_ID, state));
    }

    /**
     * The client sends the key presses it queued while it was connecting, so
     * tapping Enter through the login sends one more selection to the channel
     * that the player has just entered. No character may be picked on that
     * connection, and closing it threw the player out of the game. Never act on
     * such a packet, only drop it.
     */
    private static boolean isLateSelection(final MapleClient c) {
        return c.getPlayer() != null;
    }

    public static final void character_WithoutSecondPassword(final SeekableLittleEndianAccessor slea, final MapleClient c) {
        if (isLateSelection(c)) {
            return;
        }
        final int charId = slea.readInt();

         if (!c.login_Auth(charId)) {
         c.getSession().close();
         return;
         }
         if (c.getIdleTask() != null) {
            c.getIdleTask().cancel(true);
         }
         c.updateLoginState(MapleClient.LOGIN_SERVER_TRANSITION, c.getSessionIPAddress());
        sendServerIP(c, charId);
    }

    public static final void character_WithSecondPassword(final SeekableLittleEndianAccessor slea, final MapleClient c) {
        if (isLateSelection(c)) {
            return;
        }
        final String password = slea.readMapleAsciiString();
        final int charId = slea.readInt();

        if (loginFailCount(c) || c.getSecondPassword() == null || !c.login_Auth(charId)) { // This should not happen unless player is hacking
            c.getSession().close();
            return;
        }
        if (c.checkSecondPassword(password)) {
            c.updateMacs(slea.readMapleAsciiString());
            if (c.getIdleTask() != null) {
                c.getIdleTask().cancel(true);
            }
            c.updateLoginState(MapleClient.LOGIN_SERVER_TRANSITION, c.getSessionIPAddress());
            sendServerIP(c, charId);
        } else {
            c.send(LoginPacket.secondPwError((byte) 0x14));
        }
    }

    /**
     * Sends the player off to the channel they picked - or, if that channel
     * was retired in the meantime (tms.Count can go down while the server
     * runs), to the lowest one still serving. This used to be
     * {@code ChannelServer.getInstance(c.getChannel()).getIP()} inline, which
     * threw on a channel that was no longer there and left the client hanging
     * on the character-select screen.
     */
    private static void sendServerIP(final MapleClient c, final int charId) {
        final ChannelServer cs = ChannelServer.servingOrFallback(c.getChannel());
        if (cs == null) {
            c.getSession().close();
            return;
        }
        c.setChannel(cs.getChannel());
        c.send(ServerPacket.getServerIP(Integer.parseInt(cs.getIP().split(":")[1]), charId));
    }
}
