package handling.cashshop.handler;

import java.sql.SQLException;
import java.util.Map;
import java.util.HashMap;

import constants.ItemConstants;
import client.MapleClient;
import client.MapleCharacter;
import client.MapleCharacterUtil;
import client.inventory.MapleInventoryType;
import client.inventory.MapleRing;
import client.inventory.IItem;
import handling.cashshop.CashShopServer;
import handling.channel.ChannelServer;
import handling.world.CharacterTransfer;
import handling.world.World;
import java.util.List;
import server.CashItemFactory;
import server.CashItemInfo;
import server.MapleInventoryManipulator;
import server.MapleItemInformationProvider;
import tools.packet.MTSCSPacket;
import tools.packet.ServerPacket;
import tools.Pair;
import tools.data.input.SeekableLittleEndianAccessor;

public class CashShopOperation {

    private static final System.Logger LOG = System.getLogger(CashShopOperation.class.getName());

    public static void leaveCS(final SeekableLittleEndianAccessor slea, final MapleClient c, final MapleCharacter chr) {
        CashShopServer.getPlayerStorageMTS().deregisterPlayer(chr);
        CashShopServer.getPlayerStorage().deregisterPlayer(chr);
        c.updateLoginState(MapleClient.LOGIN_SERVER_TRANSITION, c.getSessionIPAddress());

        try {
            // The channel this player came from may have been retired while
            // they were shopping (tms.Count can go down at runtime); send them
            // to the lowest one still serving instead.
            final ChannelServer back = ChannelServer.servingOrFallback(c.getChannel());
            if (back == null) {
                c.getSession().close();
                return;
            }
            c.setChannel(back.getChannel());
            World.channelChange_Data(new CharacterTransfer(chr), chr.getId(), back.getChannel());
            c.send(ServerPacket.getChannelChange(Integer.parseInt(back.getIP().split(":")[1])));
        } finally {
            chr.saveToDB(false, true);
            c.setPlayer(null);
            c.setReceiving(false);
        }
    }

    public static void enterCS(final int playerid, final MapleClient c) {
        CharacterTransfer transfer = CashShopServer.getPlayerStorage().getPendingCharacter(playerid);
        boolean mts = false;
        if (transfer == null) {
            transfer = CashShopServer.getPlayerStorageMTS().getPendingCharacter(playerid);
            mts = true;
            if (transfer == null) {
                c.getSession().close();
                return;
            }
        }
        MapleCharacter chr = MapleCharacter.reconstructChr(transfer, c, false);

        c.setPlayer(chr);
        c.setAccID(chr.getAccountID());

        if (!c.checkIPAddress()) { // Remote hack
            c.getSession().close();
            return;
        }

        final int state = c.getLoginState();
        boolean allowLogin = false;
        if (state == MapleClient.LOGIN_SERVER_TRANSITION || state == MapleClient.CHANGE_CHANNEL) {
            if (!World.isCharacterListConnected(c.loadCharacterNames(c.getWorld()))) {
                allowLogin = true;
            }
        }
        if (!allowLogin) {
            c.setPlayer(null);
            c.getSession().close();
            return;
        }
        c.updateLoginState(MapleClient.LOGIN_LOGGEDIN, c.getSessionIPAddress());
        if (mts) {
 // D9：MTS（拍賣場）入口。MTSStorage 與 MTSOperation.MTSUpdate 都還在，但 Start 從來
 // 沒有呼叫 MTSStorage.load()（那兩行啟動項在 E12 被刪掉了），所以直接解開只會拿到一個
 // 空的 storage。要啟用得連初始化一起補——這正是 CLAUDE.md 說「接上了但從未啟動」的那一組。
 //           CashShopServer.getPlayerStorageMTS().registerPlayer(chr);
 //           c.send(MTSCSPacket.startMTS(chr, c));
 //           MTSOperation.mtsUpdate(MTSStorage.getInstance().getCart(c.getPlayer().getId()), c);
        } else {
            CashShopServer.getPlayerStorage().registerPlayer(chr);
            MTSCSPacket.warpCS(c).forEach(c::send);
            csUpdate(c);
        }
    }

    public static void csUpdate(final MapleClient c) {
        c.send(MTSCSPacket.getCSGifts(c));
        c.send(MTSCSPacket.showAcc(c));
        doCSPackets(c);
        c.send(MTSCSPacket.sendWishList(c.getPlayer(), false));
    }

    public static void couponCode(final String code, final MapleClient c) {
        boolean validcode = false;
        int type = -1;
        int item = -1;

        try {
            validcode = MapleCharacterUtil.getNXCodeValid(code.toUpperCase(), validcode);
        } catch (SQLException e) {
            LOG.log(System.Logger.Level.ERROR, "檢查優惠序號失敗，視為無效序號", e);
        }

        if (validcode) {
            try {
                type = MapleCharacterUtil.getNXCodeType(code);
                item = MapleCharacterUtil.getNXCodeItem(code);
            } catch (SQLException e) {
                LOG.log(System.Logger.Level.ERROR, "讀取優惠序號內容失敗", e);
            }
            if (type != 4) {
                try {
                    MapleCharacterUtil.setNXCodeUsed(c.getPlayer().getName(), code);
                } catch (SQLException e) {
                    LOG.log(System.Logger.Level.ERROR, "標記優惠序號為已使用失敗，該序號可能被重複使用", e);
                }
            }
            /*
             * Explanation of type!
             * Basically, this makes coupon codes do
             * different things!
             *
             * Type 1: A-Cash,
             * Type 2: Maple Points
             * Type 3: Item.. use SN
             * Type 4: A-Cash Coupon that can be used over and over
             * Type 5: Mesos
             */
            Map<Integer, IItem> itemz = new HashMap<>();
            int maplePoints = 0, mesos = 0;
            switch (type) {
                case 1:
                case 2:
                    c.getPlayer().modifyCSPoints(type, item, false);
                    maplePoints = item;
                    break;
                case 3:
                    CashItemInfo itez = CashItemFactory.getInstance().getItem(item);
                    if (itez == null) {
                        c.send(MTSCSPacket.sendCSFail(0));
                        doCSPackets(c);
                        return;
                    }
                    byte slot = MapleInventoryManipulator.addId(c, itez.getId(), (short) 1, "");
                    if (slot <= -1) {
                        c.send(MTSCSPacket.sendCSFail(0));
                        doCSPackets(c);
                        return;
                    } else {
                        itemz.put(item, c.getPlayer().getInventory(ItemConstants.getInventoryType(item)).getItem(slot));
                    }
                    break;
                case 4:
                    c.getPlayer().modifyCSPoints(1, item, false);
                    maplePoints = item;
                    break;
                case 5:
                    c.getPlayer().gainMeso(item, false);
                    mesos = item;
                    break;
            }
            c.send(MTSCSPacket.showCouponRedeemedItem(itemz, mesos, maplePoints, c));
        } else {
            c.send(MTSCSPacket.sendCSFail(validcode ? 0xA5 : 0xA7)); //A1, 9F
        }
        doCSPackets(c);
    }

    public static final void buyCashItem(final SeekableLittleEndianAccessor slea, final MapleClient c, final MapleCharacter chr) {
        final int action = slea.readByte();
        if (action == 0) {
            slea.skip(2);
            couponCode(slea.readMapleAsciiString(), c);
        } else if (action == 3) {
            final byte type = slea.readByte() ==0 ?(byte)1 : (byte)2;
            final CashItemInfo item = CashItemFactory.getInstance().getItem(slea.readInt());

            if (item != null && chr.getCSPoints(type) >= item.getPrice()) {
                if (!item.genderEquals(c.getPlayer().getGender())) {
                    c.send(MTSCSPacket.sendCSFail(0xA6));
                    doCSPackets(c);
                    return;
                } else if (c.getPlayer().getCashInventory().getItemsSize() >= 100) {
                    c.send(MTSCSPacket.sendCSFail(0xB1));
                    doCSPackets(c);
                    return;
                }
                for (int i : ItemConstants.cashBlock) {
                    if (item.getId() == i) {
                        c.getPlayer().dropMessage(1, ItemConstants.getCashBlockedMsg(item.getId()));
                        doCSPackets(c);
                        return;
                    }
                }
                chr.modifyCSPoints(type, -item.getPrice(), false);
                IItem itemz = chr.getCashInventory().toItem(item);
                if (itemz != null && itemz.getUniqueId() > 0 && itemz.getItemId() == item.getId() && itemz.getQuantity() == item.getCount()) {
                    chr.getCashInventory().addToInventory(itemz);
                    c.send(MTSCSPacket.showBoughtCSItem(itemz, item.getSN(), c.getAccID()));
                } else {
                    c.send(MTSCSPacket.sendCSFail(0));
                }
            } else {
                c.send(MTSCSPacket.sendCSFail(0));
            }
        } else if (isGiftAction(action)) {
            sendGift(slea, c, action != 4);
        } else if (action == 5) { // Wishlist
            chr.clearWishlist();
            if (slea.available() < 40) {
                c.send(MTSCSPacket.sendCSFail(0));
                doCSPackets(c);
                return;
            }
            int[] wishlist = new int[10];
            for (int i = 0; i < 10; i++) {
                wishlist[i] = slea.readInt();
            }
            chr.setWishlist(wishlist);
            c.send(MTSCSPacket.sendWishList(chr, true));

        } else if (action == 6) { // Increase inv
            final byte useCash = slea.readByte() ==0 ?(byte)1 : (byte)2;
            final boolean coupon = slea.readByte() > 0;
            if (coupon) {
                final MapleInventoryType type = getInventoryType(slea.readInt());

                if (chr.getCSPoints(useCash) >= 100 && chr.getInventory(type).getSlotLimit() < 89) {
                    chr.modifyCSPoints(useCash, -100, false);
                    chr.getInventory(type).addSlot((byte) 8);
                    chr.dropMessage(1, "Slots has been increased to " + chr.getInventory(type).getSlotLimit());
                } else {
                    c.send(MTSCSPacket.sendCSFail(0xA4));
                }
            } else {
        byte inv = slea.readByte();
                final MapleInventoryType type = MapleInventoryType.getByType(inv);

                if (chr.getCSPoints(useCash) >= 100 && chr.getInventory(type).getSlotLimit() < 93) {
                    chr.modifyCSPoints(useCash, -100, false);
                    chr.getInventory(type).addSlot((byte) 4);
                    c.send(MTSCSPacket.increasedInvSlots(inv, chr.getInventory(type).getSlotLimit()));
                } else {
                    c.send(MTSCSPacket.sendCSFail(0xA4));
                }
            }

        } else if (action == 7) { // Increase slot space
            final byte useCash = slea.readByte() ==0 ?(byte)1 : (byte)2;
            if (chr.getCSPoints(useCash) >= 100 && chr.getStorage().getSlots() < 45) {
                chr.modifyCSPoints(useCash, -100, false);
                chr.getStorage().increaseSlots((byte) 4);
                chr.getStorage().saveToDB();
                chr.dropMessage(1, "倉庫欄位增加至 " +chr.getStorage().getSlots());
            } else {
                c.send(MTSCSPacket.sendCSFail(0xA4));
            }
        } else if (action == 8) { //...9 = pendant slot expansion
            slea.readByte();
            CashItemInfo item = CashItemFactory.getInstance().getItem(slea.readInt());
            int slots = c.getCharacterSlots();
            if (item == null || c.getPlayer().getCSPoints(1) < item.getPrice() || slots > 15) {
                c.send(MTSCSPacket.sendCSFail(0));
                doCSPackets(c);
                return;
            }
            c.getPlayer().modifyCSPoints(1, -item.getPrice(), false);
            if (c.gainCharacterSlot()) {
                c.send(MTSCSPacket.increasedStorageSlots(slots + 1));
            } else {
                c.send(MTSCSPacket.sendCSFail(0));
            }
        } else if (action == 13) { //get item from csinventory
            //uniqueid, 00 01 01 00, type->position(short)
            IItem item = c.getPlayer().getCashInventory().findByCashId((int) slea.readLong());
            if (item != null && item.getQuantity() > 0 && MapleInventoryManipulator.checkSpace(c, item.getItemId(), item.getQuantity(), item.getOwner())) {
                IItem item_ = item.copy();
                short pos = MapleInventoryManipulator.addbyItem(c, item_, true);
                if (pos >= 0) {
                    if (item_.getPet() != null) {
                        item_.getPet().setInventoryPosition(pos);
                        c.getPlayer().addPet(item_.getPet());
                    }
                    c.getPlayer().getCashInventory().removeFromInventory(item);
                    c.send(MTSCSPacket.confirmFromCSInventory(item_, pos));
                } else {
                    c.send(MTSCSPacket.sendCSFail(0xB1));
                }
            } else {
                c.send(MTSCSPacket.sendCSFail(0xB1));
            }
        } else if (action == 14) { //put item in cash inventory
            int uniqueid = (int) slea.readLong();
            MapleInventoryType type = MapleInventoryType.getByType(slea.readByte());
            IItem item = c.getPlayer().getInventory(type).findByUniqueId(uniqueid);
            if (item != null && item.getQuantity() > 0 && item.getUniqueId() > 0 && c.getPlayer().getCashInventory().getItemsSize() < 100) {
                IItem item_ = item.copy();
        c.getPlayer().getInventory(type).removeItem(item.getPosition(), item.getQuantity(), false);
                if (item_.getPet() != null) {
                    c.getPlayer().removePetCS(item_.getPet());
                }
                item_.setPosition((byte) 0);
                c.getPlayer().getCashInventory().addToInventory(item_);
                //warning: this d/cs
                c.send(MTSCSPacket.confirmToCSInventory(item, c.getAccID(), 0 /* c.getPlayer().getCashInventory().getSNForItem(item)*/));
            } else {
                c.send(MTSCSPacket.sendCSFail(0xB1));
            }
        } else if (action == 26){ // 26 = sell cash item.
            slea.readMapleAsciiString(); // as13
            IItem item = c.getPlayer().getCashInventory().findByCashId((int) slea.readLong());
            if (item != null && item.getQuantity() > 0 && MapleInventoryManipulator.checkSpace(c, item.getItemId(), item.getQuantity(), item.getOwner())) {
                chr.modifyCSPoints(2, 5, false);
                c.getPlayer().getCashInventory().removeFromInventory(item);
                c.getPlayer().dropMessage(1, "獲得了 5 點楓葉點數");
                
            }
            doCSPackets(c);
            return ;
        } else if (action == 29 || action == 35) { //35 = friendship, 29 = crush
            slea.readMapleAsciiString(); // as13
            final CashItemInfo item = CashItemFactory.getInstance().getItem(slea.readInt());
            final String partnerName = slea.readMapleAsciiString();
            final String msg = slea.readMapleAsciiString();
            if (item == null || !ItemConstants.isEffectRing(item.getId()) || c.getPlayer().getCSPoints(1) < item.getPrice() || msg.length() > 73 || msg.length() < 1) {
                c.send(MTSCSPacket.sendCSFail(0));
                doCSPackets(c);
                return;
            } else if (!item.genderEquals(c.getPlayer().getGender())) {
                c.send(MTSCSPacket.sendCSFail(0xA6));
                doCSPackets(c);
                return;
            } else if (c.getPlayer().getCashInventory().getItemsSize() >= 100) {
                c.send(MTSCSPacket.sendCSFail(0xB1));
                doCSPackets(c);
                return;
            }
            for (int i : ItemConstants.cashBlock) { //just incase hacker
                if (item.getId() == i) {
                    c.getPlayer().dropMessage(1, ItemConstants.getCashBlockedMsg(item.getId()));
                    doCSPackets(c);
                    return;
                }
            }
            Pair<Integer, Pair<Integer, Integer>> info = MapleCharacterUtil.getInfoByName(partnerName, c.getPlayer().getWorld());
            if (info == null || info.getLeft().intValue() <= 0 || info.getLeft().intValue() == c.getPlayer().getId()) {
                c.send(MTSCSPacket.sendCSFail(0xB4)); //9E v75
                doCSPackets(c);
                return;
            } else if (info.getRight().getLeft().intValue() == c.getAccID()) {
                c.send(MTSCSPacket.sendCSFail(0xA3)); //9D v75
                doCSPackets(c);
                return;
            } else {
                if (info.getRight().getRight().intValue() == c.getPlayer().getGender() && action == 30) {
                    c.send(MTSCSPacket.sendCSFail(0xA1)); //9B v75
                    doCSPackets(c);
                    return;
                }

                int err = MapleRing.createRing(item.getId(), c.getPlayer(), partnerName, msg, info.getLeft().intValue(), item.getSN());

                if (err != 1) {
                    c.send(MTSCSPacket.sendCSFail(0)); //9E v75
                    doCSPackets(c);
                    return;
                }
                c.getPlayer().modifyCSPoints(1, -item.getPrice(), false);
                c.send(MTSCSPacket.sendGift(item.getPrice(), item.getId(), item.getCount(), partnerName,false));
            }

        } else if (action == 30) {
            slea.skip(1);
            final CashItemInfo item = CashItemFactory.getInstance().getItem(slea.readInt());
            List<CashItemInfo> ccc = null;
            if (item != null) {
                ccc = CashItemFactory.getInstance().getPackageItems(item.getId());
            }
            if (item == null || ccc == null || c.getPlayer().getCSPoints(1) < item.getPrice()) {
                c.send(MTSCSPacket.sendCSFail(0));
                doCSPackets(c);
                return;
            } else if (!item.genderEquals(c.getPlayer().getGender())) {
                c.send(MTSCSPacket.sendCSFail(0xA6));
                doCSPackets(c);
                return;
            } else if (c.getPlayer().getCashInventory().getItemsSize() >= (100 - ccc.size())) {
                c.send(MTSCSPacket.sendCSFail(0xB1));
                doCSPackets(c);
                return;
            }
            for (int iz : ItemConstants.cashBlock) {
                if (item.getId() == iz) {
                    c.getPlayer().dropMessage(1, ItemConstants.getCashBlockedMsg(item.getId()));
                    doCSPackets(c);
                    return;
                }
            }
            Map<Integer, IItem> ccz = new HashMap<>();
            for (CashItemInfo i : ccc) {
                for (int iz : ItemConstants.cashBlock) {
                    if (i.getId() == iz) {
                        continue;
                    }
                }
                IItem itemz = c.getPlayer().getCashInventory().toItem(i);
                if (itemz == null || itemz.getUniqueId() <= 0 || itemz.getItemId() != i.getId()) {
                    continue;
                }
                ccz.put(i.getSN(), itemz);
                c.getPlayer().getCashInventory().addToInventory(itemz);
            }
            chr.modifyCSPoints(1, -item.getPrice(), false);
            c.send(MTSCSPacket.showBoughtCSPackage(ccz, c.getAccID()));

        } else if (action == 32) {
            final CashItemInfo item = CashItemFactory.getInstance().getItem(slea.readInt());
            if (item == null || !MapleItemInformationProvider.getInstance().isQuestItem(item.getId())) {
                c.send(MTSCSPacket.sendCSFail(0));
                doCSPackets(c);
                return;
            } else if (c.getPlayer().getMeso() < item.getPrice()) {
                c.send(MTSCSPacket.sendCSFail(0xB8));
                doCSPackets(c);
                return;
            } else if (c.getPlayer().getInventory(ItemConstants.getInventoryType(item.getId())).getNextFreeSlot() < 0) {
                c.send(MTSCSPacket.sendCSFail(0xB1));
                doCSPackets(c);
                return;
            }
            for (int iz : ItemConstants.cashBlock) {
                if (item.getId() == iz) {
                    c.getPlayer().dropMessage(1, ItemConstants.getCashBlockedMsg(item.getId()));
                    doCSPackets(c);
                    return;
                }
            }
            byte pos = MapleInventoryManipulator.addId(c, item.getId(), (short) item.getCount(), null);
            if (pos < 0) {
                c.send(MTSCSPacket.sendCSFail(0xB1));
                doCSPackets(c);
                return;
            }
            chr.gainMeso(-item.getPrice(), false);
            c.send(MTSCSPacket.showBoughtCSQuestItem(item.getPrice(), (short) item.getCount(), pos, item.getId()));
        } else {
            c.send(MTSCSPacket.sendCSFail(0));

        }
        doCSPackets(c);
    }

    // v113 普通送禮為 4，套組為 31，亦接受原有的套組動作 38。
    static boolean isGiftAction(int action) {
        return action == 4 || action == 31 || action == 38;
    }

    record GiftRequest(int sn, String recipient, String message) {
        static GiftRequest read(SeekableLittleEndianAccessor slea) {
            slea.readMapleAsciiString(); // 略過 SN 前的字串
            int sn = slea.readInt();
            String recipient = slea.readMapleAsciiString();
            // 直接檢查封包中的 BIG5 位元組數。
            int length = slea.readShort();
            String message = length >= 1 && length <= 72 ? slea.readAsciiString(length) : null;
            return new GiftRequest(sn, recipient, message);
        }
    }

    static boolean validGiftContents(boolean isPackage, CashItemInfo item, List<CashItemInfo> contents) {
        if (item == null || item.getPrice() <= 0 || isPackage != CashItemInfo.isPackage(item.getId())) {
            return false;
        }
        if (!isPackage) {
            return contents == null && validGiftItem(item);
        }
        return item.getCount() > 0 && contents != null && !contents.isEmpty()
                && contents.stream().allMatch(CashShopOperation::validGiftItem);
    }

    private static boolean validGiftItem(CashItemInfo item) {
        return item != null && item.getCount() > 0 && item.getCount() <= Short.MAX_VALUE
                && ItemConstants.getInventoryType(item.getId()) != MapleInventoryType.UNDEFINED;
    }

    private static void sendGift(SeekableLittleEndianAccessor slea, MapleClient c, boolean isPackage) {
        MapleCharacter sender = c.getPlayer();
        GiftRequest request;
        try {
            request = GiftRequest.read(slea);
        } catch (IndexOutOfBoundsException | NegativeArraySizeException e) {
            sender.dropMessage(1, "送禮資料不完整，請重新操作。");
            return;
        }
        CashItemFactory factory = CashItemFactory.getInstance();
        CashItemInfo item = factory.getItem(request.sn());
        List<CashItemInfo> contents = item == null ? null : factory.getPackageItems(item.getId());
        if (!validGiftContents(isPackage, item, contents)) {
            sender.dropMessage(1, "商品或套組內容無效，無法送禮。");
            return;
        }
        if (sender.getCSPoints(1) < item.getPrice()) {
            sender.dropMessage(1, "購物商城點數不足，無法送禮。");
            return;
        }
        if (request.message() == null) {
            sender.dropMessage(1, "請輸入 1 至 72 個位元組的留言，中文字最多 36 個。");
            return;
        }
        Pair<Integer, Pair<Integer, Integer>> info = MapleCharacterUtil.getInfoByName(
                request.recipient(), sender.getWorld());
        if (info == null || info.getLeft() <= 0) {
            sender.dropMessage(1, "查不到收禮角色，請確認角色名稱與伺服器後再試。");
            return;
        }
        if (info.getLeft() == sender.getId()) {
            sender.dropMessage(1, "無法送禮給自己。");
            return;
        }
        if (info.getRight().getLeft() == c.getAccID()) {
            sender.dropMessage(1, "無法送禮給同一帳號的其他角色。");
            return;
        }
        if (!item.genderEquals(info.getRight().getRight())) {
            sender.dropMessage(1, "此商品的性別限制與收禮角色不符。");
            return;
        }
        for (int id : ItemConstants.cashBlock) {
            if (item.getId() == id) {
                sender.dropMessage(1, ItemConstants.getCashBlockedMsg(item.getId()));
                return;
            }
        }
        switch (sender.sendCashGift(item.getPrice(), info.getLeft(), request.message(), item.getSN())) {
            case SENT -> c.send(MTSCSPacket.sendGift(
                    item.getPrice(), item.getId(), item.getCount(), request.recipient(), isPackage));
            case INSUFFICIENT_POINTS -> sender.dropMessage(1, "購物商城點數不足，無法送禮。");
            case STORAGE_FAILURE -> sender.dropMessage(1, "禮物儲存失敗，請稍後再試。");
        }
    }

    private static final MapleInventoryType getInventoryType(final int id) {
        switch (id) {
            case 50200075:
                return MapleInventoryType.EQUIP;
            case 50200074:
                return MapleInventoryType.USE;
            case 50200073:
                return MapleInventoryType.ETC;
            default:
                return MapleInventoryType.UNDEFINED;
        }
    }

    private static final void doCSPackets(MapleClient c) {
        c.send(MTSCSPacket.getCSInventory(c));
        c.send(MTSCSPacket.showNXMapleTokens(c.getPlayer()));
        c.send(MTSCSPacket.enableCSUse());
        c.getPlayer().getCashInventory().checkExpire(c);
    }
}
