package server;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;

import client.inventory.Equip;
import client.inventory.IItem;
import client.inventory.ItemFlag;
import constants.ItemConstants;
import client.MapleCharacter;
import client.MapleClient;
import client.inventory.MapleInventoryType;
import provider.MapleData;
import provider.MapleDataDirectoryEntry;
import provider.MapleDataFileEntry;
import provider.MapleDataProvider;
import provider.MapleDataProviderFactory;
import provider.MapleDataTool;
import server.StructSetItem.SetItem;
import tools.Pair;
import tools.StringUtil;

public class MapleItemInformationProvider {

    private static final System.Logger LOG = System.getLogger(MapleItemInformationProvider.class.getName());

    private final static MapleItemInformationProvider instance = new MapleItemInformationProvider();
    protected final MapleDataProvider etcData = MapleDataProviderFactory.getDataProvider(new File(System.getProperty("net.sf.odinms.wzpath") + "/Etc.wz"));
    protected final MapleDataProvider itemData = MapleDataProviderFactory.getDataProvider(new File(System.getProperty("net.sf.odinms.wzpath") + "/Item.wz"));
    protected final MapleDataProvider equipData = MapleDataProviderFactory.getDataProvider(new File(System.getProperty("net.sf.odinms.wzpath") + "/Character.wz"));
    protected final MapleDataProvider stringData = MapleDataProviderFactory.getDataProvider(new File(System.getProperty("net.sf.odinms.wzpath") + "/String.wz"));
    protected volatile MapleData cashStringData = stringData.getData("Cash.img");
    protected volatile MapleData consumeStringData = stringData.getData("Consume.img");
    protected volatile MapleData eqpStringData = stringData.getData("Eqp.img");
    protected volatile MapleData etcStringData = stringData.getData("Etc.img");
    protected volatile MapleData insStringData = stringData.getData("Ins.img");
    protected volatile MapleData petStringData = stringData.getData("Pet.img");
    // All caches below are read/populated from up to 16 concurrent packet-handler
    // threads (MINA's default ExecutorFilter pool), so every one of them is backed
    // by ConcurrentHashMap rather than plain HashMap/LinkedHashMap. A few
    // (nameCache/descCache/msgCache) deliberately cache a "not found" answer as
    // null; since ConcurrentHashMap forbids null values, those use the NULL_STRING
    // sentinel below instead. itemNameCache is left as a plain ArrayList: nothing
    // in this class ever writes to it (getAllItems() always recomputes into a
    // fresh local list), so it is not actually a concurrently-modified cache.
    private static final String NULL_STRING = new String("MapleItemInformationProvider#NULL_STRING");
    protected final Map<Integer, List<Integer>> scrollReqCache = new ConcurrentHashMap<>();
    protected final Map<Integer, Short> slotMaxCache = new ConcurrentHashMap<>();
    protected final Map<Integer, List<StructPotentialItem>> potentialCache = new ConcurrentHashMap<>();
    protected final Map<Integer, MapleStatEffect> itemEffects = new ConcurrentHashMap<>();
    protected final Map<Integer, Map<String, Integer>> equipStatsCache = new ConcurrentHashMap<>();
    protected final Map<Integer, Map<String, Byte>> itemMakeStatsCache = new ConcurrentHashMap<>();
    protected final Map<Integer, Short> itemMakeLevel = new ConcurrentHashMap<>();
    protected final Map<Integer, Equip> equipCache = new ConcurrentHashMap<>();
    protected final Map<Integer, Double> priceCache = new ConcurrentHashMap<>();
    protected final Map<Integer, Integer> wholePriceCache = new ConcurrentHashMap<>();
    protected final Map<Integer, Integer> projectileWatkCache = new ConcurrentHashMap<>();
    protected final Map<Integer, Integer> monsterBookID = new ConcurrentHashMap<>();
    protected final Map<Integer, String> nameCache = new ConcurrentHashMap<>();
    protected final Map<Integer, String> descCache = new ConcurrentHashMap<>();
    protected final Map<Integer, String> msgCache = new ConcurrentHashMap<>();
    protected final Map<Integer, MapleInventoryType> inventoryTypeCache = new ConcurrentHashMap<>();
    protected final Map<Integer, Short> petFlagInfo = new ConcurrentHashMap<>();

    protected final Map<Integer, Map<String, Integer>> SkillStatsCache = new ConcurrentHashMap<>();
    protected final Map<Integer, Byte> consumeOnPickupCache = new ConcurrentHashMap<>();
    protected final Map<Integer, Boolean> itemExistsCache = new ConcurrentHashMap<>();
    protected final Map<Integer, Boolean> dropRestrictionCache = new ConcurrentHashMap<>();
    protected final Map<Integer, Boolean> accCache = new ConcurrentHashMap<>();
    protected final Map<Integer, Boolean> pickupRestrictionCache = new ConcurrentHashMap<>();
    protected final Map<Integer, Integer> stateChangeCache = new ConcurrentHashMap<>();
    protected final Map<Integer, Integer> mesoCache = new ConcurrentHashMap<>();
    protected final Map<Integer, Boolean> notSaleCache = new ConcurrentHashMap<>();
    protected final Map<Integer, Integer> karmaEnabledCache = new ConcurrentHashMap<>();
    protected final Map<Integer, Boolean> isQuestItemCache = new ConcurrentHashMap<>();
    protected final Map<Integer, Boolean> blockPickupCache = new ConcurrentHashMap<>();
    protected final Map<Integer, List<Integer>> petsCanConsumeCache = new ConcurrentHashMap<>();
    protected final Map<Integer, Boolean> logoutExpireCache = new ConcurrentHashMap<>();
    protected final Map<Integer, List<Pair<Integer, Integer>>> summonMobCache = new ConcurrentHashMap<>();
    protected final List<Pair<Integer, String>> itemNameCache = new ArrayList<>();
    protected final Map<Integer, Map<Integer, Map<String, Integer>>> equipIncsCache = new ConcurrentHashMap<>();
    protected final Map<Integer, Map<Integer, List<Integer>>> equipSkillsCache = new ConcurrentHashMap<>();
    protected final Map<Integer, Pair<Integer, List<StructRewardItem>>> RewardItem = new ConcurrentHashMap<>();
    protected final Map<Byte, StructSetItem> setItems = new ConcurrentHashMap<>();
    protected final Map<Integer, Pair<Integer, List<Integer>>> questItems = new ConcurrentHashMap<>();

    protected MapleItemInformationProvider() {
        LOG.log(System.Logger.Level.INFO, "Loading MapleItemInformationProvider :::");
    }

    public final void load() {
        if (setItems.size() != 0 || potentialCache.size() != 0) {
            return;
        }
        getAllItems();
        setItems.putAll(readSetItems());
        /*        final MapleData potsData = itemData.getData("ItemOption.img");
         StructPotentialItem item;
         List<StructPotentialItem> items;
         for (MapleData dat : potsData) {
         items = new LinkedList<StructPotentialItem>();
         for (MapleData level : dat.getChildByPath("level")) {
         item = new StructPotentialItem();
         item.optionType = MapleDataTool.getIntConvert("info/optionType", dat, 0);
         item.reqLevel = MapleDataTool.getIntConvert("info/reqLevel", dat, 0);
         item.face = MapleDataTool.getString("face", level, "");
         item.boss = MapleDataTool.getIntConvert("boss", level, 0) > 0;
         item.potentialID = Short.parseShort(dat.getName());
         item.attackType = (short) MapleDataTool.getIntConvert("attackType", level, 0);
         item.incMHP = (short) MapleDataTool.getIntConvert("incMHP", level, 0);
         item.incMMP = (short) MapleDataTool.getIntConvert("incMMP", level, 0);

         item.incSTR = (byte) MapleDataTool.getIntConvert("incSTR", level, 0);
         item.incDEX = (byte) MapleDataTool.getIntConvert("incDEX", level, 0);
         item.incINT = (byte) MapleDataTool.getIntConvert("incINT", level, 0);
         item.incLUK = (byte) MapleDataTool.getIntConvert("incLUK", level, 0);
         item.incACC = (byte) MapleDataTool.getIntConvert("incACC", level, 0);
         item.incEVA = (byte) MapleDataTool.getIntConvert("incEVA", level, 0);
         item.incSpeed = (byte) MapleDataTool.getIntConvert("incSpeed", level, 0);
         item.incJump = (byte) MapleDataTool.getIntConvert("incJump", level, 0);
         item.incPAD = (byte) MapleDataTool.getIntConvert("incPAD", level, 0);
         item.incMAD = (byte) MapleDataTool.getIntConvert("incMAD", level, 0);
         item.incPDD = (byte) MapleDataTool.getIntConvert("incPDD", level, 0);
         item.incMDD = (byte) MapleDataTool.getIntConvert("incMDD", level, 0);
         item.prop = (byte) MapleDataTool.getIntConvert("prop", level, 0);
         item.time = (byte) MapleDataTool.getIntConvert("time", level, 0);
         item.incSTRr = (byte) MapleDataTool.getIntConvert("incSTRr", level, 0);
         item.incDEXr = (byte) MapleDataTool.getIntConvert("incDEXr", level, 0);
         item.incINTr = (byte) MapleDataTool.getIntConvert("incINTr", level, 0);
         item.incLUKr = (byte) MapleDataTool.getIntConvert("incLUKr", level, 0);
         item.incMHPr = (byte) MapleDataTool.getIntConvert("incMHPr", level, 0);
         item.incMMPr = (byte) MapleDataTool.getIntConvert("incMMPr", level, 0);
         item.incACCr = (byte) MapleDataTool.getIntConvert("incACCr", level, 0);
         item.incEVAr = (byte) MapleDataTool.getIntConvert("incEVAr", level, 0);
         item.incPADr = (byte) MapleDataTool.getIntConvert("incPADr", level, 0);
         item.incMADr = (byte) MapleDataTool.getIntConvert("incMADr", level, 0);
         item.incPDDr = (byte) MapleDataTool.getIntConvert("incPDDr", level, 0);
         item.incMDDr = (byte) MapleDataTool.getIntConvert("incMDDr", level, 0);
         item.incCr = (byte) MapleDataTool.getIntConvert("incCr", level, 0);
         item.incDAMr = (byte) MapleDataTool.getIntConvert("incDAMr", level, 0);
         item.RecoveryHP = (byte) MapleDataTool.getIntConvert("RecoveryHP", level, 0);
         item.RecoveryMP = (byte) MapleDataTool.getIntConvert("RecoveryMP", level, 0);
         item.HP = (byte) MapleDataTool.getIntConvert("HP", level, 0);
         item.MP = (byte) MapleDataTool.getIntConvert("MP", level, 0);
         item.level = (byte) MapleDataTool.getIntConvert("level", level, 0);
         item.ignoreTargetDEF = (byte) MapleDataTool.getIntConvert("ignoreTargetDEF", level, 0);
         item.ignoreDAM = (byte) MapleDataTool.getIntConvert("ignoreDAM", level, 0);
         item.DAMreflect = (byte) MapleDataTool.getIntConvert("DAMreflect", level, 0);
         item.mpconReduce = (byte) MapleDataTool.getIntConvert("mpconReduce", level, 0);
         item.mpRestore = (byte) MapleDataTool.getIntConvert("mpRestore", level, 0);
         item.incMesoProp = (byte) MapleDataTool.getIntConvert("incMesoProp", level, 0);
         item.incRewardProp = (byte) MapleDataTool.getIntConvert("incRewardProp", level, 0);
         item.incAllskill = (byte) MapleDataTool.getIntConvert("incAllskill", level, 0);
         item.ignoreDAMr = (byte) MapleDataTool.getIntConvert("ignoreDAMr", level, 0);
         item.RecoveryUP = (byte) MapleDataTool.getIntConvert("RecoveryUP", level, 0);
         switch (item.potentialID) {
         case 31001:
         case 31002:
         case 31003:
         case 31004:
         item.skillID = (short) (item.potentialID - 23001);
         break;
         default:
         item.skillID = 0;
         break;
         }
         items.add(item);
         }
         potentialCache.put(Integer.parseInt(dat.getName()), items);
         }*/
    }

    /**
     * Reads the item data again, for {@link WzReload}. Everything that can be
     * damaged is read first, so that an error leaves the old data in use.
     */
    public final void reload() {
        final MapleData cash = stringData.getData("Cash.img");
        final MapleData consume = stringData.getData("Consume.img");
        final MapleData eqp = stringData.getData("Eqp.img");
        final MapleData etc = stringData.getData("Etc.img");
        final MapleData ins = stringData.getData("Ins.img");
        final MapleData pet = stringData.getData("Pet.img");
        final Map<Byte, StructSetItem> sets = readSetItems();

        cashStringData = cash;
        consumeStringData = consume;
        eqpStringData = eqp;
        etcStringData = etc;
        insStringData = ins;
        petStringData = pet;
        setItems.putAll(sets);
        setItems.keySet().retainAll(sets.keySet());
        scrollReqCache.clear();
        slotMaxCache.clear();
        potentialCache.clear();
        itemEffects.clear();
        equipStatsCache.clear();
        itemMakeStatsCache.clear();
        itemMakeLevel.clear();
        equipCache.clear();
        priceCache.clear();
        wholePriceCache.clear();
        projectileWatkCache.clear();
        monsterBookID.clear();
        nameCache.clear();
        descCache.clear();
        msgCache.clear();
        inventoryTypeCache.clear();
        petFlagInfo.clear();
        SkillStatsCache.clear();
        consumeOnPickupCache.clear();
        itemExistsCache.clear();
        dropRestrictionCache.clear();
        accCache.clear();
        pickupRestrictionCache.clear();
        stateChangeCache.clear();
        mesoCache.clear();
        notSaleCache.clear();
        karmaEnabledCache.clear();
        isQuestItemCache.clear();
        blockPickupCache.clear();
        petsCanConsumeCache.clear();
        logoutExpireCache.clear();
        summonMobCache.clear();
        equipIncsCache.clear();
        equipSkillsCache.clear();
        RewardItem.clear();
        questItems.clear();
    }

    private Map<Byte, StructSetItem> readSetItems() {
        final Map<Byte, StructSetItem> sets = new HashMap<>();
        final MapleData setsData = etcData.getData("SetItemInfo.img");
        StructSetItem itemz;
        SetItem itez;
        for (MapleData dat : setsData) {
            itemz = new StructSetItem();
            itemz.setItemID = Byte.parseByte(dat.getName());
            itemz.completeCount = (byte) MapleDataTool.getIntConvert("completeCount", dat, 0);
            for (MapleData level : dat.getChildByPath("ItemID")) {
                itemz.itemIDs.add(MapleDataTool.getIntConvert(level));
            }
            for (MapleData level : dat.getChildByPath("Effect")) {
                itez = new SetItem();
                itez.incPDD = MapleDataTool.getIntConvert("incPDD", level, 0);
                itez.incMDD = MapleDataTool.getIntConvert("incMDD", level, 0);
                itez.incSTR = MapleDataTool.getIntConvert("incSTR", level, 0);
                itez.incDEX = MapleDataTool.getIntConvert("incDEX", level, 0);
                itez.incINT = MapleDataTool.getIntConvert("incINT", level, 0);
                itez.incLUK = MapleDataTool.getIntConvert("incLUK", level, 0);
                itez.incACC = MapleDataTool.getIntConvert("incACC", level, 0);
                itez.incPAD = MapleDataTool.getIntConvert("incPAD", level, 0);
                itez.incMAD = MapleDataTool.getIntConvert("incMAD", level, 0);
                itez.incSpeed = MapleDataTool.getIntConvert("incSpeed", level, 0);
                itez.incMHP = MapleDataTool.getIntConvert("incMHP", level, 0);
                itez.incMMP = MapleDataTool.getIntConvert("incMMP", level, 0);
                itemz.items.put(Integer.parseInt(level.getName()), itez);
            }
            sets.put(itemz.setItemID, itemz);
        }
        return sets;
    }

    public final List<StructPotentialItem> getPotentialInfo(final int potId) {
        return potentialCache.get(potId);
    }

    public final Map<Integer, List<StructPotentialItem>> getAllPotentialInfo() {
        return potentialCache;
    }

    public static final MapleItemInformationProvider getInstance() {
        return instance;
    }

    public final List<Pair<Integer, String>> getAllItems() {
        if (itemNameCache.size() != 0) {
            return itemNameCache;
        }
        final List<Pair<Integer, String>> itemPairs = new ArrayList<>();
        MapleData itemsData;

        itemsData = stringData.getData("Cash.img");
        for (final MapleData itemFolder : itemsData.getChildren()) {
            itemPairs.add(new Pair<>(Integer.parseInt(itemFolder.getName()), MapleDataTool.getString("name", itemFolder, "NO-NAME")));
        }

        itemsData = stringData.getData("Consume.img");
        for (final MapleData itemFolder : itemsData.getChildren()) {
            itemPairs.add(new Pair<>(Integer.parseInt(itemFolder.getName()), MapleDataTool.getString("name", itemFolder, "NO-NAME")));
        }

        itemsData = stringData.getData("Eqp.img").getChildByPath("Eqp");
        for (final MapleData eqpType : itemsData.getChildren()) {
            for (final MapleData itemFolder : eqpType.getChildren()) {
                itemPairs.add(new Pair<>(Integer.parseInt(itemFolder.getName()), MapleDataTool.getString("name", itemFolder, "NO-NAME")));
            }
        }

        itemsData = stringData.getData("Etc.img").getChildByPath("Etc");
        for (final MapleData itemFolder : itemsData.getChildren()) {
            itemPairs.add(new Pair<>(Integer.parseInt(itemFolder.getName()), MapleDataTool.getString("name", itemFolder, "NO-NAME")));
        }

        itemsData = stringData.getData("Ins.img");
        for (final MapleData itemFolder : itemsData.getChildren()) {
            itemPairs.add(new Pair<>(Integer.parseInt(itemFolder.getName()), MapleDataTool.getString("name", itemFolder, "NO-NAME")));
        }

        itemsData = stringData.getData("Pet.img");
        for (final MapleData itemFolder : itemsData.getChildren()) {
            itemPairs.add(new Pair<>(Integer.parseInt(itemFolder.getName()), MapleDataTool.getString("name", itemFolder, "NO-NAME")));
        }
        return itemPairs;
    }

    protected final MapleData getStringData(final int itemId) {
        String cat = null;
        MapleData data;

        if (itemId >= 5010000) {
            data = cashStringData;
        } else if (itemId >= 2000000 && itemId < 3000000) {
            data = consumeStringData;
        } else if ((itemId >= 1142000 && itemId < 1143000) || (itemId >= 1010000 && itemId < 1040000) || (itemId >= 1122000 && itemId < 1123000)) {
            data = eqpStringData;
            cat = "Accessory";
        } else if (itemId >= 1000000 && itemId < 1010000) {
            data = eqpStringData;
            cat = "Cap";
        } else if (itemId >= 1102000 && itemId < 1103000) {
            data = eqpStringData;
            cat = "Cape";
        } else if (itemId >= 1040000 && itemId < 1050000) {
            data = eqpStringData;
            cat = "Coat";
        } else if (itemId >= 20000 && itemId < 22000) {
            data = eqpStringData;
            cat = "Face";
        } else if (itemId >= 1080000 && itemId < 1090000) {
            data = eqpStringData;
            cat = "Glove";
        } else if (itemId >= 30000 && itemId < 32000) {
            data = eqpStringData;
            cat = "Hair";
        } else if (itemId >= 1050000 && itemId < 1060000) {
            data = eqpStringData;
            cat = "Longcoat";
        } else if (itemId >= 1060000 && itemId < 1070000) {
            data = eqpStringData;
            cat = "Pants";
        } else if (itemId >= 1610000 && itemId < 1660000) {
            data = eqpStringData;
            cat = "Mechanic";
        } else if (itemId >= 1802000 && itemId < 1810000) {
            data = eqpStringData;
            cat = "PetEquip";
        } else if (itemId >= 1920000 && itemId < 2000000) {
            data = eqpStringData;
            cat = "Dragon";
        } else if (itemId >= 1112000 && itemId < 1120000) {
            data = eqpStringData;
            cat = "Ring";
        } else if (itemId >= 1092000 && itemId < 1100000) {
            data = eqpStringData;
            cat = "Shield";
        } else if (itemId >= 1070000 && itemId < 1080000) {
            data = eqpStringData;
            cat = "Shoes";
        } else if (itemId >= 1900000 && itemId < 1920000) {
            data = eqpStringData;
            cat = "Taming";
        } else if (itemId >= 1300000 && itemId < 1800000) {
            data = eqpStringData;
            cat = "Weapon";
        } else if (itemId >= 4000000 && itemId < 5000000) {
            data = etcStringData;
        } else if (itemId >= 3000000 && itemId < 4000000) {
            data = insStringData;
        } else if (itemId >= 5000000 && itemId < 5010000) {
            data = petStringData;
        } else {
            return null;
        }
        if (cat == null) {
            return data.getChildByPath(String.valueOf(itemId));
        } else {
            return data.getChildByPath("Eqp/" + cat + "/" + itemId);
        }
    }

    protected final MapleData getItemData(final int itemId) {
        MapleData ret = null;
        final String idStr = "0" + String.valueOf(itemId);
        MapleDataDirectoryEntry root = itemData.getRoot();
        for (final MapleDataDirectoryEntry topDir : root.getSubdirectories()) {
            // img 用編號前 4 碼命名，新版資料拆開的檔用 5 或 6 碼
            final List<String> images = new ArrayList<>();
            for (final MapleDataFileEntry iFile : topDir.getFiles()) {
                if (ItemConstants.getItemImageDigits(itemId, iFile.getName()) > 0) {
                    images.add(iFile.getName());
                } else if (iFile.getName().equals(idStr.substring(1) + ".img")) {
                    return itemData.getData(topDir.getName() + "/" + iFile.getName());
                }
            }
            if (!images.isEmpty()) {
                // 和客戶端一樣，用碼數最多、又有這個道具的檔
                images.sort((a, b) -> b.length() - a.length());
                for (final String image : images) {
                    final MapleData data = itemData.getData(topDir.getName() + "/" + image);
                    final MapleData item = data == null ? null : data.getChildByPath(idStr);
                    if (item != null) {
                        return item;
                    }
                }
                return null;
            }
        }
        root = equipData.getRoot();
        for (final MapleDataDirectoryEntry topDir : root.getSubdirectories()) {
            if (topDir.getEntry(idStr + ".img") != null) {
                return equipData.getData(topDir.getName() + "/" + idStr + ".img");
            }
        }
        return ret;
    }

    /**
     * returns the maximum of items in one slot
     */
    public final short getSlotMax(final MapleClient c, final int itemId) {
        final Short cached = slotMaxCache.get(itemId);
        if (cached != null) {
            return cached;
        }
        short ret = 0;
        final MapleData item = getItemData(itemId);
        if (item != null) {
            final MapleData smEntry = item.getChildByPath("info/slotMax");
            if (smEntry == null) {
                if (getInventoryType(itemId) == MapleInventoryType.EQUIP) {
                    ret = 1;
                } else {
                    ret = 100;
                }
            } else {
                ret = (short) MapleDataTool.getInt(smEntry);
            }
        }
        slotMaxCache.put(itemId, ret);
        return ret;
    }

    public final int getWholePrice(final int itemId) {
        final Integer cached = wholePriceCache.get(itemId);
        if (cached != null) {
            return cached;
        }
        final MapleData item = getItemData(itemId);
        if (item == null) {
            return -1;
        }
        int pEntry = 0;
        final MapleData pData = item.getChildByPath("info/price");
        if (pData == null) {
            return -1;
        }
        pEntry = MapleDataTool.getInt(pData);

        wholePriceCache.put(itemId, pEntry);
        return pEntry;
    }

    public final double getPrice(final int itemId) {
        final Double cached = priceCache.get(itemId);
        if (cached != null) {
            return cached;
        }
        final MapleData item = getItemData(itemId);
        if (item == null) {
            return -1;
        }
        double pEntry = 0.0;
        MapleData pData = item.getChildByPath("info/unitPrice");
        if (pData != null) {
            try {
                pEntry = MapleDataTool.getDouble(pData);
            } catch (Exception e) {
                pEntry = (double) MapleDataTool.getIntConvert(pData);
            }
        } else {
            pData = item.getChildByPath("info/price");
            if (pData == null) {
                return -1;
            }
            pEntry = (double) MapleDataTool.getIntConvert(pData);
        }
        if (itemId == 2070019 || itemId == 2330007) {
            pEntry = 1.0;
        }
        priceCache.put(itemId, pEntry);
        return pEntry;
    }

    public final Map<String, Byte> getItemMakeStats(final int itemId) {
        final Map<String, Byte> cached = itemMakeStatsCache.get(itemId);
        if (cached != null) {
            return cached;
        }
        if (itemId / 10000 != 425) {
            return null;
        }
        final Map<String, Byte> ret = new LinkedHashMap<>();
        final MapleData item = getItemData(itemId);
        if (item == null) {
            return null;
        }
        final MapleData info = item.getChildByPath("info");
        if (info == null) {
            return null;
        }
        ret.put("incPAD", (byte) MapleDataTool.getInt("incPAD", info, 0)); // WATK
        ret.put("incMAD", (byte) MapleDataTool.getInt("incMAD", info, 0)); // MATK
        ret.put("incACC", (byte) MapleDataTool.getInt("incACC", info, 0)); // ACC
        ret.put("incEVA", (byte) MapleDataTool.getInt("incEVA", info, 0)); // AVOID
        ret.put("incSpeed", (byte) MapleDataTool.getInt("incSpeed", info, 0)); // SPEED
        ret.put("incJump", (byte) MapleDataTool.getInt("incJump", info, 0)); // JUMP
        ret.put("incMaxHP", (byte) MapleDataTool.getInt("incMaxHP", info, 0)); // HP
        ret.put("incMaxMP", (byte) MapleDataTool.getInt("incMaxMP", info, 0)); // MP
        ret.put("incSTR", (byte) MapleDataTool.getInt("incSTR", info, 0)); // STR
        ret.put("incINT", (byte) MapleDataTool.getInt("incINT", info, 0)); // INT
        ret.put("incLUK", (byte) MapleDataTool.getInt("incLUK", info, 0)); // LUK
        ret.put("incDEX", (byte) MapleDataTool.getInt("incDEX", info, 0)); // DEX
//	ret.put("incReqLevel", MapleDataTool.getInt("incReqLevel", info, 0)); // IDK!
        ret.put("randOption", (byte) MapleDataTool.getInt("randOption", info, 0)); // Black Crystal Wa/MA
        ret.put("randStat", (byte) MapleDataTool.getInt("randStat", info, 0)); // Dark Crystal - Str/Dex/int/Luk

        itemMakeStatsCache.put(itemId, ret);
        return ret;
    }

    private int rand(int min, int max) {
        return Math.abs(Randomizer.rand(min, max));
    }

    public Equip levelUpEquip(Equip equip, Map<String, Integer> sta) {
        Equip nEquip = (Equip) equip.copy();
        //is this all the stats?
        try {
            for (Entry<String, Integer> stat : sta.entrySet()) {
                if (stat.getKey().equals("STRMin")) {
                    nEquip.setStr((short) (nEquip.getStr() + rand(stat.getValue().intValue(), sta.get("STRMax").intValue())));
                } else if (stat.getKey().equals("DEXMin")) {
                    nEquip.setDex((short) (nEquip.getDex() + rand(stat.getValue().intValue(), sta.get("DEXMax").intValue())));
                } else if (stat.getKey().equals("INTMin")) {
                    nEquip.setInt((short) (nEquip.getInt() + rand(stat.getValue().intValue(), sta.get("INTMax").intValue())));
                } else if (stat.getKey().equals("LUKMin")) {
                    nEquip.setLuk((short) (nEquip.getLuk() + rand(stat.getValue().intValue(), sta.get("LUKMax").intValue())));
                } else if (stat.getKey().equals("PADMin")) {
                    nEquip.setWatk((short) (nEquip.getWatk() + rand(stat.getValue().intValue(), sta.get("PADMax").intValue())));
                } else if (stat.getKey().equals("PDDMin")) {
                    nEquip.setWdef((short) (nEquip.getWdef() + rand(stat.getValue().intValue(), sta.get("PDDMax").intValue())));
                } else if (stat.getKey().equals("MADMin")) {
                    nEquip.setMatk((short) (nEquip.getMatk() + rand(stat.getValue().intValue(), sta.get("MADMax").intValue())));
                } else if (stat.getKey().equals("MDDMin")) {
                    nEquip.setMdef((short) (nEquip.getMdef() + rand(stat.getValue().intValue(), sta.get("MDDMax").intValue())));
                } else if (stat.getKey().equals("ACCMin")) {
                    nEquip.setAcc((short) (nEquip.getAcc() + rand(stat.getValue().intValue(), sta.get("ACCMax").intValue())));
                } else if (stat.getKey().equals("EVAMin")) {
                    nEquip.setAvoid((short) (nEquip.getAvoid() + rand(stat.getValue().intValue(), sta.get("EVAMax").intValue())));
                } else if (stat.getKey().equals("SpeedMin")) {
                    nEquip.setSpeed((short) (nEquip.getSpeed() + rand(stat.getValue().intValue(), sta.get("SpeedMax").intValue())));
                } else if (stat.getKey().equals("JumpMin")) {
                    nEquip.setJump((short) (nEquip.getJump() + rand(stat.getValue().intValue(), sta.get("JumpMax").intValue())));
                } else if (stat.getKey().equals("MHPMin")) {
                    nEquip.setHp((short) (nEquip.getHp() + rand(stat.getValue().intValue(), sta.get("MHPMax").intValue())));
                } else if (stat.getKey().equals("MMPMin")) {
                    nEquip.setMp((short) (nEquip.getMp() + rand(stat.getValue().intValue(), sta.get("MMPMax").intValue())));
                } else if (stat.getKey().equals("MaxHPMin")) {
                    nEquip.setHp((short) (nEquip.getHp() + rand(stat.getValue().intValue(), sta.get("MaxHPMax").intValue())));
                } else if (stat.getKey().equals("MaxMPMin")) {
                    nEquip.setMp((short) (nEquip.getMp() + rand(stat.getValue().intValue(), sta.get("MaxMPMax").intValue())));
                }
            }
        } catch (NullPointerException e) {
            //catch npe because obviously the wz have some error XD
            // ERROR: the remaining stats are skipped, so the equip comes back
            // levelled only as far as the bad entry.
            LOG.log(System.Logger.Level.ERROR, "Error levelling up equip " + nEquip.getItemId(), e);
        }
        return nEquip;
    }

    public final Map<Integer, Map<String, Integer>> getEquipIncrements(final int itemId) {
        final Map<Integer, Map<String, Integer>> cached = equipIncsCache.get(itemId);
        if (cached != null) {
            return cached;
        }
        final Map<Integer, Map<String, Integer>> ret = new LinkedHashMap<>();
        final MapleData item = getItemData(itemId);
        if (item == null) {
            return null;
        }
        final MapleData info = item.getChildByPath("info/level/info");
        if (info == null) {
            return null;
        }
        for (MapleData dat : info.getChildren()) {
            Map<String, Integer> incs = new HashMap<>();
            for (MapleData data : dat.getChildren()) { //why we have to do this? check if number has skills or not
                if (data.getName().length() > 3) {
                    incs.put(data.getName().substring(3), MapleDataTool.getIntConvert(data.getName(), dat, 0));
                }
            }
            ret.put(Integer.parseInt(dat.getName()), incs);
        }
        equipIncsCache.put(itemId, ret);
        return ret;
    }

    public final Map<Integer, List<Integer>> getEquipSkills(final int itemId) {
        final Map<Integer, List<Integer>> cached = equipSkillsCache.get(itemId);
        if (cached != null) {
            return cached;
        }
        final Map<Integer, List<Integer>> ret = new LinkedHashMap<>();
        final MapleData item = getItemData(itemId);
        if (item == null) {
            return null;
        }
        final MapleData info = item.getChildByPath("info/level/case");
        if (info == null) {
            return null;
        }
        for (MapleData dat : info.getChildren()) {
            for (MapleData data : dat.getChildren()) { //why we have to do this? check if number has skills or not
                if (data.getName().length() == 1) { //the numbers all them are one digit. everything else isnt so we're lucky here..
                    List<Integer> adds = new ArrayList<>();
                    for (MapleData skil : data.getChildByPath("Skill").getChildren()) {
                        adds.add(MapleDataTool.getIntConvert("id", skil, 0));
                    }
                    ret.put(Integer.parseInt(data.getName()), adds);
                }
            }
        }
        equipSkillsCache.put(itemId, ret);
        return ret;
    }

    public final Map<String, Integer> getEquipStats(final int itemId) {
        final Map<String, Integer> cached = equipStatsCache.get(itemId);
        if (cached != null) {
            return cached;
        }
        final Map<String, Integer> ret = new LinkedHashMap<>();
        final MapleData item = getItemData(itemId);
        if (item == null) {
            return null;
        }
        final MapleData info = item.getChildByPath("info");
        if (info == null) {
            return null;
        }
        for (final MapleData data : info.getChildren()) {
            if (data.getName().startsWith("inc")) {
                ret.put(data.getName().substring(3), MapleDataTool.getIntConvert(data));
            }
        }
        ret.put("tuc", MapleDataTool.getInt("tuc", info, 0));
        ret.put("reqLevel", MapleDataTool.getInt("reqLevel", info, 0));
        ret.put("reqJob", MapleDataTool.getInt("reqJob", info, 0));
        ret.put("reqSTR", MapleDataTool.getInt("reqSTR", info, 0));
        ret.put("reqDEX", MapleDataTool.getInt("reqDEX", info, 0));
        ret.put("reqINT", MapleDataTool.getInt("reqINT", info, 0));
        ret.put("reqLUK", MapleDataTool.getInt("reqLUK", info, 0));
        ret.put("reqPOP", MapleDataTool.getInt("reqPOP", info, 0));
        ret.put("cash", MapleDataTool.getInt("cash", info, 0));
        ret.put("canLevel", info.getChildByPath("level") == null ? 0 : 1);
        ret.put("cursed", MapleDataTool.getInt("cursed", info, 0));
        ret.put("success", MapleDataTool.getInt("success", info, 0));
        ret.put("setItemID", MapleDataTool.getInt("setItemID", info, 0));
        ret.put("equipTradeBlock", MapleDataTool.getInt("equipTradeBlock", info, 0));
        ret.put("durability", MapleDataTool.getInt("durability", info, -1));

        if (ItemConstants.isMagicWeapon(itemId)) {
            ret.put("elemDefault", MapleDataTool.getInt("elemDefault", info, 100));
            ret.put("incRMAS", MapleDataTool.getInt("incRMAS", info, 100)); // Poison
            ret.put("incRMAF", MapleDataTool.getInt("incRMAF", info, 100)); // Fire
            ret.put("incRMAL", MapleDataTool.getInt("incRMAL", info, 100)); // Lightning
            ret.put("incRMAI", MapleDataTool.getInt("incRMAI", info, 100)); // Ice
        }

        equipStatsCache.put(itemId, ret);
        return ret;
    }

    public final boolean canEquip(final Map<String, Integer> stats, final int itemid, final int level, final int job, final int fame, final int str, final int dex, final int luk, final int int_, final int supremacy) {
        if ((level + supremacy) >= stats.get("reqLevel") && str >= stats.get("reqSTR") && dex >= stats.get("reqDEX") && luk >= stats.get("reqLUK") && int_ >= stats.get("reqINT")) {
            final int fameReq = stats.get("reqPOP");
            if (fameReq != 0 && fame < fameReq) {
                return false;
            }
            return true;
        }
        return false;
    }

    public final int getReqLevel(final int itemId) {
        if (getEquipStats(itemId) == null) {
            return 0;
        }
        return getEquipStats(itemId).get("reqLevel");
    }

    public final int getSlots(final int itemId) {
        if (getEquipStats(itemId) == null) {
            return 0;
        }
        return getEquipStats(itemId).get("tuc");
    }

    public final int getSetItemID(final int itemId) {
        if (getEquipStats(itemId) == null) {
            return 0;
        }
        return getEquipStats(itemId).get("setItemID");
    }

    public final StructSetItem getSetItem(final int setItemId) {
        return setItems.get((byte) setItemId);
    }

    public final List<Integer> getScrollReqs(final int itemId) {
        final List<Integer> cached = scrollReqCache.get(itemId);
        if (cached != null) {
            return cached;
        }
        final List<Integer> ret = new ArrayList<>();
        final MapleData data = getItemData(itemId).getChildByPath("req");

        if (data == null) {
            return ret;
        }
        for (final MapleData req : data.getChildren()) {
            ret.add(MapleDataTool.getInt(req));
        }
        scrollReqCache.put(itemId, ret);
        return ret;
    }

    public final IItem scrollEquipWithId(final IItem equip, final IItem scrollId, final boolean ws, final MapleCharacter chr, final int vegas) {
        if (equip.getType() == 1) { // See IItem.java
            final Equip nEquip = (Equip) equip;
            final Map<String, Integer> stats = getEquipStats(scrollId.getItemId());
            final Map<String, Integer> eqstats = getEquipStats(equip.getItemId());
            final int succ = (ItemConstants.isTablet(scrollId.getItemId()) ? ItemConstants.getSuccessTablet(scrollId.getItemId(), nEquip.getLevel()) : ((ItemConstants.isEquipScroll(scrollId.getItemId()) || ItemConstants.isPotentialScroll(scrollId.getItemId()) ? 0 : stats.get("success"))));
            final int curse = (ItemConstants.isTablet(scrollId.getItemId()) ? ItemConstants.getCurseTablet(scrollId.getItemId(), nEquip.getLevel()) : ((ItemConstants.isEquipScroll(scrollId.getItemId()) || ItemConstants.isPotentialScroll(scrollId.getItemId()) ? 0 : stats.get("cursed"))));
            int success = succ + (vegas == 5610000 && succ == 10 ? 20 : (vegas == 5610001 && succ == 60 ? 30 : 0));
            if (ItemConstants.isPotentialScroll(scrollId.getItemId()) || ItemConstants.isEquipScroll(scrollId.getItemId()) || Randomizer.nextInt(100) < success) {
                switch (scrollId.getItemId()) {
                    case 2049000:
                    case 2049001:
                    case 2049002:
                    case 2049003:
                    case 2049004:
                    case 2049005: {
                        if (nEquip.getLevel() + nEquip.getUpgradeSlots() < eqstats.get("tuc")) {
                            nEquip.setUpgradeSlots((byte) (nEquip.getUpgradeSlots() + 1));
                        }
                        break;
                    }
                    case 2049006:
                    case 2049007:
                    case 2049008: {
                        if (nEquip.getLevel() + nEquip.getUpgradeSlots() < eqstats.get("tuc")) {
                            nEquip.setUpgradeSlots((byte) (nEquip.getUpgradeSlots() + 2));
                        }
                        break;
                    }
                    case 2040727: // Spikes on shoe, prevents slip
                    {
                        byte flag = nEquip.getFlag();
                        flag = (byte) (flag | ItemFlag.SPIKES.getValue()); // ItemFlag 的值都 <= 0x10，位元或不會超出 byte
                        nEquip.setFlag(flag);
                        break;
                    }
                    case 2041058: // Cape for Cold protection
                    {
                        byte flag = nEquip.getFlag();
                        flag = (byte) (flag | ItemFlag.COLD.getValue()); // ItemFlag 的值都 <= 0x10，位元或不會超出 byte
                        nEquip.setFlag(flag);
                        break;
                    }
                    default: {
                        if (ItemConstants.isChaosScroll(scrollId.getItemId())) {
                            final int z = ItemConstants.getChaosNumber(scrollId.getItemId());
                            if (nEquip.getStr() > 0) {
                                nEquip.setStr((short) (nEquip.getStr() + Randomizer.nextInt(z) * (Randomizer.nextBoolean() ? 1 : -1)));
                            }
                            if (nEquip.getDex() > 0) {
                                nEquip.setDex((short) (nEquip.getDex() + Randomizer.nextInt(z) * (Randomizer.nextBoolean() ? 1 : -1)));
                            }
                            if (nEquip.getInt() > 0) {
                                nEquip.setInt((short) (nEquip.getInt() + Randomizer.nextInt(z) * (Randomizer.nextBoolean() ? 1 : -1)));
                            }
                            if (nEquip.getLuk() > 0) {
                                nEquip.setLuk((short) (nEquip.getLuk() + Randomizer.nextInt(z) * (Randomizer.nextBoolean() ? 1 : -1)));
                            }
                            if (nEquip.getWatk() > 0) {
                                nEquip.setWatk((short) (nEquip.getWatk() + Randomizer.nextInt(z) * (Randomizer.nextBoolean() ? 1 : -1)));
                            }
                            if (nEquip.getWdef() > 0) {
                                nEquip.setWdef((short) (nEquip.getWdef() + Randomizer.nextInt(z) * (Randomizer.nextBoolean() ? 1 : -1)));
                            }
                            if (nEquip.getMatk() > 0) {
                                nEquip.setMatk((short) (nEquip.getMatk() + Randomizer.nextInt(z) * (Randomizer.nextBoolean() ? 1 : -1)));
                            }
                            if (nEquip.getMdef() > 0) {
                                nEquip.setMdef((short) (nEquip.getMdef() + Randomizer.nextInt(z) * (Randomizer.nextBoolean() ? 1 : -1)));
                            }
                            if (nEquip.getAcc() > 0) {
                                nEquip.setAcc((short) (nEquip.getAcc() + Randomizer.nextInt(z) * (Randomizer.nextBoolean() ? 1 : -1)));
                            }
                            if (nEquip.getAvoid() > 0) {
                                nEquip.setAvoid((short) (nEquip.getAvoid() + Randomizer.nextInt(z) * (Randomizer.nextBoolean() ? 1 : -1)));
                            }
                            if (nEquip.getSpeed() > 0) {
                                nEquip.setSpeed((short) (nEquip.getSpeed() + Randomizer.nextInt(z) * (Randomizer.nextBoolean() ? 1 : -1)));
                            }
                            if (nEquip.getJump() > 0) {
                                nEquip.setJump((short) (nEquip.getJump() + Randomizer.nextInt(z) * (Randomizer.nextBoolean() ? 1 : -1)));
                            }
                            if (nEquip.getHp() > 0) {
                                nEquip.setHp((short) (nEquip.getHp() + Randomizer.nextInt(z) * (Randomizer.nextBoolean() ? 1 : -1)));
                            }
                            if (nEquip.getMp() > 0) {
                                nEquip.setMp((short) (nEquip.getMp() + Randomizer.nextInt(z) * (Randomizer.nextBoolean() ? 1 : -1)));
                            }
                            break;
                        } else if (ItemConstants.isEquipScroll(scrollId.getItemId())) {
                            final int chanc = Math.max((scrollId.getItemId() == 2049300 ? 100 : 80) - (nEquip.getEnhance() * 10), 10);
                            if (Randomizer.nextInt(100) >= chanc) {
                                return null; //destroyed, nib
                            }
                            if (nEquip.getStr() > 0 || Randomizer.nextInt(50) == 1) { //1/50
                                nEquip.setStr((short) (nEquip.getStr() + Randomizer.nextInt(5)));
                            }
                            if (nEquip.getDex() > 0 || Randomizer.nextInt(50) == 1) { //1/50
                                nEquip.setDex((short) (nEquip.getDex() + Randomizer.nextInt(5)));
                            }
                            if (nEquip.getInt() > 0 || Randomizer.nextInt(50) == 1) { //1/50
                                nEquip.setInt((short) (nEquip.getInt() + Randomizer.nextInt(5)));
                            }
                            if (nEquip.getLuk() > 0 || Randomizer.nextInt(50) == 1) { //1/50
                                nEquip.setLuk((short) (nEquip.getLuk() + Randomizer.nextInt(5)));
                            }
                            if (nEquip.getWatk() > 0 && ItemConstants.isWeapon(nEquip.getItemId())) {
                                nEquip.setWatk((short) (nEquip.getWatk() + Randomizer.nextInt(5)));
                            }
                            if (nEquip.getWdef() > 0 || Randomizer.nextInt(40) == 1) { //1/40
                                nEquip.setWdef((short) (nEquip.getWdef() + Randomizer.nextInt(5)));
                            }
                            if (nEquip.getMatk() > 0 && ItemConstants.isWeapon(nEquip.getItemId())) {
                                nEquip.setMatk((short) (nEquip.getMatk() + Randomizer.nextInt(5)));
                            }
                            if (nEquip.getMdef() > 0 || Randomizer.nextInt(40) == 1) { //1/40
                                nEquip.setMdef((short) (nEquip.getMdef() + Randomizer.nextInt(5)));
                            }
                            if (nEquip.getAcc() > 0 || Randomizer.nextInt(20) == 1) { //1/20
                                nEquip.setAcc((short) (nEquip.getAcc() + Randomizer.nextInt(5)));
                            }
                            if (nEquip.getAvoid() > 0 || Randomizer.nextInt(20) == 1) { //1/20
                                nEquip.setAvoid((short) (nEquip.getAvoid() + Randomizer.nextInt(5)));
                            }
                            if (nEquip.getSpeed() > 0 || Randomizer.nextInt(10) == 1) { //1/10
                                nEquip.setSpeed((short) (nEquip.getSpeed() + Randomizer.nextInt(5)));
                            }
                            if (nEquip.getJump() > 0 || Randomizer.nextInt(10) == 1) { //1/10
                                nEquip.setJump((short) (nEquip.getJump() + Randomizer.nextInt(5)));
                            }
                            if (nEquip.getHp() > 0 || Randomizer.nextInt(5) == 1) { //1/5
                                nEquip.setHp((short) (nEquip.getHp() + Randomizer.nextInt(5)));
                            }
                            if (nEquip.getMp() > 0 || Randomizer.nextInt(5) == 1) { //1/5
                                nEquip.setMp((short) (nEquip.getMp() + Randomizer.nextInt(5)));
                            }
                            nEquip.setEnhance((byte) (nEquip.getEnhance() + 1));
                            break;
                        } else if (ItemConstants.isPotentialScroll(scrollId.getItemId())) {
                            if (nEquip.getState() == 0) {
                                final int chanc = scrollId.getItemId() == 2049400 ? 90 : 70;
                                if (Randomizer.nextInt(100) >= chanc) {
                                    return null; //destroyed, nib
                                }
                                nEquip.resetPotential();
                            }
                            break;
                        } else {
                            for (Entry<String, Integer> stat : stats.entrySet()) {
                                final String key = stat.getKey();

                                if (key.equals("STR")) {
                                    nEquip.setStr((short) (nEquip.getStr() + stat.getValue().intValue()));
                                } else if (key.equals("DEX")) {
                                    nEquip.setDex((short) (nEquip.getDex() + stat.getValue().intValue()));
                                } else if (key.equals("INT")) {
                                    nEquip.setInt((short) (nEquip.getInt() + stat.getValue().intValue()));
                                } else if (key.equals("LUK")) {
                                    nEquip.setLuk((short) (nEquip.getLuk() + stat.getValue().intValue()));
                                } else if (key.equals("PAD")) {
                                    nEquip.setWatk((short) (nEquip.getWatk() + stat.getValue().intValue()));
                                } else if (key.equals("PDD")) {
                                    nEquip.setWdef((short) (nEquip.getWdef() + stat.getValue().intValue()));
                                } else if (key.equals("MAD")) {
                                    nEquip.setMatk((short) (nEquip.getMatk() + stat.getValue().intValue()));
                                } else if (key.equals("MDD")) {
                                    nEquip.setMdef((short) (nEquip.getMdef() + stat.getValue().intValue()));
                                } else if (key.equals("ACC")) {
                                    nEquip.setAcc((short) (nEquip.getAcc() + stat.getValue().intValue()));
                                } else if (key.equals("EVA")) {
                                    nEquip.setAvoid((short) (nEquip.getAvoid() + stat.getValue().intValue()));
                                } else if (key.equals("Speed")) {
                                    nEquip.setSpeed((short) (nEquip.getSpeed() + stat.getValue().intValue()));
                                } else if (key.equals("Jump")) {
                                    nEquip.setJump((short) (nEquip.getJump() + stat.getValue().intValue()));
                                } else if (key.equals("MHP")) {
                                    nEquip.setHp((short) (nEquip.getHp() + stat.getValue().intValue()));
                                } else if (key.equals("MMP")) {
                                    nEquip.setMp((short) (nEquip.getMp() + stat.getValue().intValue()));
                                } else if (key.equals("MHPr")) {
                                    nEquip.setHpR((short) (nEquip.getHpR() + stat.getValue().intValue()));
                                } else if (key.equals("MMPr")) {
                                    nEquip.setMpR((short) (nEquip.getMpR() + stat.getValue().intValue()));
                                }
                            }
                            break;
                        }
                    }
                }
                if (!ItemConstants.isCleanSlate(scrollId.getItemId()) && !ItemConstants.isSpecialScroll(scrollId.getItemId()) && !ItemConstants.isEquipScroll(scrollId.getItemId()) && !ItemConstants.isPotentialScroll(scrollId.getItemId())) {
                    nEquip.setUpgradeSlots((byte) (nEquip.getUpgradeSlots() - 1));
                    nEquip.setLevel((byte) (nEquip.getLevel() + 1));
                }
            } else {
                if (!ws && !ItemConstants.isCleanSlate(scrollId.getItemId()) && !ItemConstants.isSpecialScroll(scrollId.getItemId()) && !ItemConstants.isEquipScroll(scrollId.getItemId()) && !ItemConstants.isPotentialScroll(scrollId.getItemId())) {
                    nEquip.setUpgradeSlots((byte) (nEquip.getUpgradeSlots() - 1));
                }
                if (Randomizer.nextInt(100) < curse) {
                    return null;
                }
            }
        }
        return equip;
    }

    public final IItem getEquipById(final int equipId) {
        return getEquipById(equipId, -1);
    }

    public final IItem getEquipById(final int equipId, final int ringId) {
        final Equip nEquip = new Equip(equipId, (byte) 0, ringId, (byte) 0);
        nEquip.setQuantity((short) 1);
        final Map<String, Integer> stats = getEquipStats(equipId);
        if (stats != null) {
            for (Entry<String, Integer> stat : stats.entrySet()) {
                final String key = stat.getKey();

                if (key.equals("STR")) {
                    nEquip.setStr((short) stat.getValue().intValue());
                } else if (key.equals("DEX")) {
                    nEquip.setDex((short) stat.getValue().intValue());
                } else if (key.equals("INT")) {
                    nEquip.setInt((short) stat.getValue().intValue());
                } else if (key.equals("LUK")) {
                    nEquip.setLuk((short) stat.getValue().intValue());
                } else if (key.equals("PAD")) {
                    nEquip.setWatk((short) stat.getValue().intValue());
                } else if (key.equals("PDD")) {
                    nEquip.setWdef((short) stat.getValue().intValue());
                } else if (key.equals("MAD")) {
                    nEquip.setMatk((short) stat.getValue().intValue());
                } else if (key.equals("MDD")) {
                    nEquip.setMdef((short) stat.getValue().intValue());
                } else if (key.equals("ACC")) {
                    nEquip.setAcc((short) stat.getValue().intValue());
                } else if (key.equals("EVA")) {
                    nEquip.setAvoid((short) stat.getValue().intValue());
                } else if (key.equals("Speed")) {
                    nEquip.setSpeed((short) stat.getValue().intValue());
                } else if (key.equals("Jump")) {
                    nEquip.setJump((short) stat.getValue().intValue());
                } else if (key.equals("MHP")) {
                    nEquip.setHp((short) stat.getValue().intValue());
                } else if (key.equals("MMP")) {
                    nEquip.setMp((short) stat.getValue().intValue());
                } else if (key.equals("MHPr")) {
                    nEquip.setHpR((short) stat.getValue().intValue());
                } else if (key.equals("MMPr")) {
                    nEquip.setMpR((short) stat.getValue().intValue());
                } else if (key.equals("tuc")) {
                    nEquip.setUpgradeSlots(stat.getValue().byteValue());
                } else if (key.equals("Craft")) {
                    nEquip.setHands(stat.getValue().shortValue());
                } else if (key.equals("durability")) {
                    nEquip.setDurability(stat.getValue().intValue());
//                } else if (key.equals("afterImage")) {
                }
            }
        }
        equipCache.put(equipId, nEquip);
        return nEquip.copy();
    }

    private final short getRandStat(final short defaultValue, final int maxRange) {
        if (defaultValue == 0) {
            return 0;
        }
        // vary no more than ceil of 10% of stat
        final int lMaxRange = (int) Math.min(Math.ceil(defaultValue * 0.1), maxRange);

        return (short) ((defaultValue - lMaxRange) + Math.floor(Math.random() * (lMaxRange * 2 + 1)));
    }

    public final Equip randomizeStats(final Equip equip) {
        equip.setStr(getRandStat(equip.getStr(), 5));
        equip.setDex(getRandStat(equip.getDex(), 5));
        equip.setInt(getRandStat(equip.getInt(), 5));
        equip.setLuk(getRandStat(equip.getLuk(), 5));
        equip.setMatk(getRandStat(equip.getMatk(), 5));
        equip.setWatk(getRandStat(equip.getWatk(), 5));
        equip.setAcc(getRandStat(equip.getAcc(), 5));
        equip.setAvoid(getRandStat(equip.getAvoid(), 5));
        equip.setJump(getRandStat(equip.getJump(), 5));
        equip.setHands(getRandStat(equip.getHands(), 5));
        equip.setSpeed(getRandStat(equip.getSpeed(), 5));
        equip.setWdef(getRandStat(equip.getWdef(), 10));
        equip.setMdef(getRandStat(equip.getMdef(), 10));
        equip.setHp(getRandStat(equip.getHp(), 10));
        equip.setMp(getRandStat(equip.getMp(), 10));
        return equip;
    }

    public final MapleStatEffect getItemEffect(final int itemId) {
        MapleStatEffect ret = itemEffects.get(Integer.valueOf(itemId));
        if (ret == null) {
            final MapleData item = getItemData(itemId);
            if (item == null) {
                return null;
            }
            ret = MapleStatEffect.loadItemEffectFromData(item.getChildByPath("spec"), itemId);
            // loadItemEffectFromData() can come back null; ConcurrentHashMap can't
            // hold a null value, and the original code effectively never cached
            // it either (the ret == null check above re-triggers a reload every
            // time), so just skip caching that case, same net effect as before.
            if (ret != null) {
                itemEffects.put(Integer.valueOf(itemId), ret);
            }
        }
        return ret;
    }

    public final List<Pair<Integer, Integer>> getSummonMobs(final int itemId) {
        final List<Pair<Integer, Integer>> cached = summonMobCache.get(itemId);
        if (cached != null) {
            return cached;
        }
        if (!ItemConstants.isSummonSack(itemId)) {
            return null;
        }
        final MapleData data = getItemData(itemId).getChildByPath("mob");
        if (data == null) {
            return null;
        }
        final List<Pair<Integer, Integer>> mobPairs = new ArrayList<>();

        for (final MapleData child : data.getChildren()) {
            mobPairs.add(new Pair<>(
                    MapleDataTool.getIntConvert("id", child),
                    MapleDataTool.getIntConvert("prob", child)));
        }
        summonMobCache.put(itemId, mobPairs);
        return mobPairs;
    }

    public final int getCardMobId(final int id) {
        if (id == 0) {
            return 0;
        }
        final Integer cached = monsterBookID.get(id);
        if (cached != null) {
            return cached;
        }
        final MapleData data = getItemData(id);
        final int monsterid = MapleDataTool.getIntConvert("info/mob", data, 0);

        if (monsterid == 0) { // Hack.
            return 0;
        }
        monsterBookID.put(id, monsterid);
        return monsterid;
    }

    public final int getWatkForProjectile(final int itemId) {
        Integer atk = projectileWatkCache.get(itemId);
        if (atk != null) {
            return atk.intValue();
        }
        final MapleData data = getItemData(itemId);
        atk = Integer.valueOf(MapleDataTool.getInt("info/incPAD", data, 0));
        projectileWatkCache.put(itemId, atk);
        return atk.intValue();
    }

    public final boolean canScroll(final int scrollid, final int itemid) {
        return (scrollid / 100) % 100 == (itemid / 10000) % 100;
    }

    public final String getName(final int itemId) {
        final String cached = nameCache.get(itemId);
        if (cached != null) {
            return cached == NULL_STRING ? null : cached;
        }
        final MapleData strings = getStringData(itemId);
        if (strings == null) {
            nameCache.put(itemId, NULL_STRING);
            return null;
        }
        final String ret = MapleDataTool.getString("name", strings, null);
        nameCache.put(itemId, ret == null ? NULL_STRING : ret);
        return ret;
    }

    public final String getDesc(final int itemId) {
        final String cached = descCache.get(itemId);
        if (cached != null) {
            return cached == NULL_STRING ? null : cached;
        }
        final MapleData strings = getStringData(itemId);
        if (strings == null) {
            descCache.put(itemId, NULL_STRING);
            return null;
        }
        final String ret = MapleDataTool.getString("desc", strings, null);
        descCache.put(itemId, ret == null ? NULL_STRING : ret);
        return ret;
    }

    public final String getMsg(final int itemId) {
        final String cached = msgCache.get(itemId);
        if (cached != null) {
            return cached == NULL_STRING ? null : cached;
        }
        final MapleData strings = getStringData(itemId);
        if (strings == null) {
            msgCache.put(itemId, NULL_STRING);
            return null;
        }
        final String ret = MapleDataTool.getString("msg", strings, null);
        msgCache.put(itemId, ret == null ? NULL_STRING : ret);
        return ret;
    }

    public final short getItemMakeLevel(final int itemId) {
        final Short cached = itemMakeLevel.get(itemId);
        if (cached != null) {
            return cached;
        }
        if (itemId / 10000 != 400) {
            return 0;
        }
        final short lvl = (short) MapleDataTool.getIntConvert("info/lv", getItemData(itemId), 0);
        itemMakeLevel.put(itemId, lvl);
        return lvl;
    }

    public final byte isConsumeOnPickup(final int itemId) {
        // 0 = not, 1 = consume on pickup, 2 = consume + party
        final Byte cached = consumeOnPickupCache.get(itemId);
        if (cached != null) {
            return cached;
        }
        final MapleData data = getItemData(itemId);
        byte consume = (byte) MapleDataTool.getIntConvert("spec/consumeOnPickup", data, 0);
        if (consume == 0) {
            consume = (byte) MapleDataTool.getIntConvert("specEx/consumeOnPickup", data, 0);
        }
        if (consume == 1) {
            if (MapleDataTool.getIntConvert("spec/party", getItemData(itemId), 0) > 0) {
                consume = 2;
            }
        }
        consumeOnPickupCache.put(itemId, consume);
        return consume;
    }

    public final boolean isDropRestricted(final int itemId) {
        final Boolean cached = dropRestrictionCache.get(itemId);
        if (cached != null) {
            return cached;
        }
        final MapleData data = getItemData(itemId);

        boolean trade = false;
        if (MapleDataTool.getIntConvert("info/tradeBlock", data, 0) == 1 || MapleDataTool.getIntConvert("info/quest", data, 0) == 1) {
            trade = true;
        }
        dropRestrictionCache.put(itemId, trade);
        return trade;
    }

    public final boolean isPickupRestricted(final int itemId) {
        final Boolean cached = pickupRestrictionCache.get(itemId);
        if (cached != null) {
            return cached;
        }
        final boolean bRestricted = MapleDataTool.getIntConvert("info/only", getItemData(itemId), 0) == 1;

        pickupRestrictionCache.put(itemId, bRestricted);
        return bRestricted;
    }

    public final boolean isAccountShared(final int itemId) {
        final Boolean cached = accCache.get(itemId);
        if (cached != null) {
            return cached;
        }
        final boolean bRestricted = MapleDataTool.getIntConvert("info/accountSharable", getItemData(itemId), 0) == 1;

        accCache.put(itemId, bRestricted);
        return bRestricted;
    }

    public final int getStateChangeItem(final int itemId) {
        final Integer cached = stateChangeCache.get(itemId);
        if (cached != null) {
            return cached;
        }
        final int triggerItem = MapleDataTool.getIntConvert("info/stateChangeItem", getItemData(itemId), 0);
        stateChangeCache.put(itemId, triggerItem);
        return triggerItem;
    }

    public final int getMeso(final int itemId) {
        final Integer cached = mesoCache.get(itemId);
        if (cached != null) {
            return cached;
        }
        final int triggerItem = MapleDataTool.getIntConvert("info/meso", getItemData(itemId), 0);
        mesoCache.put(itemId, triggerItem);
        return triggerItem;
    }

    public final boolean isKarmaEnabled(final int itemId) {
        final Integer cached = karmaEnabledCache.get(itemId);
        if (cached != null) {
            return cached == 1;
        }
        final int iRestricted = MapleDataTool.getIntConvert("info/tradeAvailable", getItemData(itemId), 0);

        karmaEnabledCache.put(itemId, iRestricted);
        return iRestricted == 1;
    }

    public final boolean isPKarmaEnabled(final int itemId) {
        final Integer cached = karmaEnabledCache.get(itemId);
        if (cached != null) {
            return cached == 2;
        }
        final int iRestricted = MapleDataTool.getIntConvert("info/tradeAvailable", getItemData(itemId), 0);

        karmaEnabledCache.put(itemId, iRestricted);
        return iRestricted == 2;
    }

    public final boolean isPickupBlocked(final int itemId) {
        final Boolean cached = blockPickupCache.get(itemId);
        if (cached != null) {
            return cached;
        }
        final boolean iRestricted = MapleDataTool.getIntConvert("info/pickUpBlock", getItemData(itemId), 0) == 1;

        blockPickupCache.put(itemId, iRestricted);
        return iRestricted;
    }

    public final boolean isLogoutExpire(final int itemId) {
        final Boolean cached = logoutExpireCache.get(itemId);
        if (cached != null) {
            return cached;
        }
        final boolean iRestricted = MapleDataTool.getIntConvert("info/expireOnLogout", getItemData(itemId), 0) == 1;

        logoutExpireCache.put(itemId, iRestricted);
        return iRestricted;
    }

    public final boolean cantSell(final int itemId) { //true = cant sell, false = can sell
        final Boolean cached = notSaleCache.get(itemId);
        if (cached != null) {
            return cached;
        }
        final boolean bRestricted = MapleDataTool.getIntConvert("info/notSale", getItemData(itemId), 0) == 1;

        notSaleCache.put(itemId, bRestricted);
        return bRestricted;
    }

    public final Pair<Integer, List<StructRewardItem>> getRewardItem(final int itemid) {
        final Pair<Integer, List<StructRewardItem>> cached = RewardItem.get(itemid);
        if (cached != null) {
            return cached;
        }
        final MapleData data = getItemData(itemid);
        if (data == null) {
            return null;
        }
        final MapleData rewards = data.getChildByPath("reward");
        if (rewards == null) {
            return null;
        }
        int totalprob = 0; // As there are some rewards with prob above 2000, we can't assume it's always 100
        List<StructRewardItem> all = new ArrayList<>();

        for (final MapleData reward : rewards) {
            // 讀取順序與改成 record 之前逐欄位指派時完全一致；
            // prob 保留原本的 (byte) 轉型（欄位型別是 short，byte 會加寬）。
            final int rewardItemId = MapleDataTool.getInt("item", reward, 0);
            final short prob = (byte) MapleDataTool.getInt("prob", reward, 0);
            final short quantity = (short) MapleDataTool.getInt("count", reward, 0);
            final String effect = MapleDataTool.getString("Effect", reward, "");
            final String worldmsg = MapleDataTool.getString("worldMsg", reward, null);
            final long period = MapleDataTool.getInt("period", reward, -1);

            final StructRewardItem struct = new StructRewardItem(rewardItemId, period, prob, quantity, effect, worldmsg);

            totalprob += struct.prob();

            all.add(struct);
        }
        Pair<Integer, List<StructRewardItem>> toreturn = new Pair<>(totalprob, all);
        RewardItem.put(itemid, toreturn);
        return toreturn;
    }

    public final Map<String, Integer> getSkillStats(final int itemId) {
        final Map<String, Integer> cached = SkillStatsCache.get(itemId);
        if (cached != null) {
            return cached;
        }
        if (!(itemId / 10000 == 228 || itemId / 10000 == 229 || itemId / 10000 == 562)) { // Skillbook and mastery book
            return null;
        }
        final MapleData item = getItemData(itemId);
        if (item == null) {
            return null;
        }
        final MapleData info = item.getChildByPath("info");
        if (info == null) {
            return null;
        }
        final Map<String, Integer> ret = new LinkedHashMap<>();
        for (final MapleData data : info.getChildren()) {
            if (data.getName().startsWith("inc")) {
                ret.put(data.getName().substring(3), MapleDataTool.getIntConvert(data));
            }
        }
        ret.put("masterLevel", MapleDataTool.getInt("masterLevel", info, 0));
        ret.put("reqSkillLevel", MapleDataTool.getInt("reqSkillLevel", info, 0));
        ret.put("success", MapleDataTool.getInt("success", info, 0));

        final MapleData skill = info.getChildByPath("skill");

        for (int i = 0; i < skill.getChildren().size(); i++) { // List of allowed skillIds
            ret.put("skillid" + i, MapleDataTool.getInt(Integer.toString(i), skill, 0));
        }
        SkillStatsCache.put(itemId, ret);
        return ret;
    }

    public final List<Integer> petsCanConsume(final int itemId) {
        final List<Integer> cached = petsCanConsumeCache.get(itemId);
        if (cached != null) {
            return cached;
        }
        final List<Integer> ret = new ArrayList<>();
        final MapleData data = getItemData(itemId);
        if (data == null || data.getChildByPath("spec") == null) {
            return ret;
        }
        int curPetId = 0;
        for (MapleData c : data.getChildByPath("spec")) {
            try {
                Integer.parseInt(c.getName());
            } catch (NumberFormatException e) {
                continue;
            }
            curPetId = MapleDataTool.getInt(c, 0);
            if (curPetId == 0) {
                break;
            }
            ret.add(Integer.valueOf(curPetId));
        }
        petsCanConsumeCache.put(itemId, ret);
        return ret;
    }

    public final boolean isQuestItem(final int itemId) {
        final Boolean cached = isQuestItemCache.get(itemId);
        if (cached != null) {
            return cached;
        }
        final boolean questItem = MapleDataTool.getIntConvert("info/quest", getItemData(itemId), 0) == 1;
        isQuestItemCache.put(itemId, questItem);
        return questItem;
    }

    public final Pair<Integer, List<Integer>> questItemInfo(final int itemId) {
        final Pair<Integer, List<Integer>> cached = questItems.get(itemId);
        if (cached != null) {
            return cached;
        }
        if (itemId / 10000 != 422 || getItemData(itemId) == null) {
            return null;
        }
        final MapleData itemD = getItemData(itemId).getChildByPath("info");
        if (itemD == null || itemD.getChildByPath("consumeItem") == null) {
            return null;
        }
        final List<Integer> consumeItems = new ArrayList<>();
        for (MapleData consume : itemD.getChildByPath("consumeItem")) {
            consumeItems.add(MapleDataTool.getInt(consume, 0));
        }
        final Pair<Integer, List<Integer>> questItem = new Pair<>(MapleDataTool.getIntConvert("questId", itemD, 0), consumeItems);
        questItems.put(itemId, questItem);
        return questItem;
    }

    public final boolean itemExists(final int itemId) {
        if (getInventoryType(itemId) == MapleInventoryType.UNDEFINED) {
            return false;
        }
        final Boolean cached = itemExistsCache.get(itemId);
        if (cached != null) {
            return cached;
        }
        final boolean ret = getItemData(itemId) != null;
        itemExistsCache.put(itemId, ret);
        return ret;
    }

    /**
     * 和 {@link #itemExists} 相同，但裝備只看有沒有圖檔，不讀內容。商城啟動時要檢查上千件，
     * 逐件讀 XML 太慢。
     */
    public final boolean itemFileExists(final int itemId) {
        if (getInventoryType(itemId) != MapleInventoryType.EQUIP) {
            return itemExists(itemId);
        }
        for (final MapleDataDirectoryEntry topDir : equipData.getRoot().getSubdirectories()) {
            if (topDir.getEntry("0" + itemId + ".img") != null) {
                return true;
            }
        }
        return false;
    }

    /**
     * 髮型或臉型的圖檔是否存在。客戶端載入不存在的外觀會當掉。
     *
     * @param type {@code "Hair"} 或 {@code "Face"}
     */
    public boolean styleExists(final String type, final int id) {
        try {
            return equipData.getData(type + "/" + StringUtil.getLeftPaddedStr(id + ".img", '0', 12)) != null;
        } catch (final RuntimeException e) { // 找不到檔案時 XMLWZFile 丟例外
            return false;
        }
    }

    public final boolean isCash(final int itemId) {
        if (getEquipStats(itemId) == null) {
            return getInventoryType(itemId) == MapleInventoryType.CASH;
        }
        return getInventoryType(itemId) == MapleInventoryType.CASH || getEquipStats(itemId).get("cash") > 0;
    }
    public final MapleInventoryType getInventoryType(int itemId) {
        final MapleInventoryType cached = inventoryTypeCache.get(itemId);
        if (cached != null) {
            return cached;
        }
        MapleInventoryType ret;
        String idStr = "0" + String.valueOf(itemId);
        MapleDataDirectoryEntry root = itemData.getRoot();
        for (MapleDataDirectoryEntry topDir : root.getSubdirectories()) {
            for (MapleDataFileEntry iFile : topDir.getFiles()) {
                if (ItemConstants.getItemImageDigits(itemId, iFile.getName()) > 0) {
                    ret = MapleInventoryType.getByWZName(topDir.getName());
                    inventoryTypeCache.put(itemId, ret);
                    return ret;
                } else if (iFile.getName().equals(idStr.substring(1) + ".img")) {
                    ret = MapleInventoryType.getByWZName(topDir.getName());
                    inventoryTypeCache.put(itemId, ret);
                    return ret;
                }
            }
        }
        root = equipData.getRoot();
        for (MapleDataDirectoryEntry topDir : root.getSubdirectories()) {
            if (topDir.getEntry(idStr + ".img") != null) {
                ret = MapleInventoryType.EQUIP;
                inventoryTypeCache.put(itemId, ret);
                return ret;
            }
        }
        ret = MapleInventoryType.UNDEFINED;
        inventoryTypeCache.put(itemId, ret);
        return ret;
    }
    public short getPetFlagInfo(int itemId) {
        // A leftover debug print, kept because removing it changes what is
        // reported; as a record it can now be silenced from Libs/logging.properties.
        LOG.log(System.Logger.Level.INFO, "ItemID = " + itemId);
        final Short cached = this.petFlagInfo.get(itemId);
        if (cached != null) {
            return cached;
        }
        short flag = 0;
        if (itemId / 10000 != 500) {
            return flag;
        }
        MapleData item = getItemData(itemId);
        if (item == null) {
            return flag;
        }
        if (MapleDataTool.getIntConvert("info/pickupItem", item, 0) > 0) {
            flag = (short) (flag | 0x1);
        }
        if (MapleDataTool.getIntConvert("info/longRange", item, 0) > 0) {
            flag = (short) (flag | 0x2);
        }
        if (MapleDataTool.getIntConvert("info/pickupAll", item, 0) > 0) {
            flag = (short) (flag | 0x4);
        }
        if (MapleDataTool.getIntConvert("info/sweepForDrop", item, 0) > 0) {
            flag = (short) (flag | 0x10);
        }
        if (MapleDataTool.getIntConvert("info/consumeHP", item, 0) > 0) {
            flag = (short) (flag | 0x20);
        }
        if (MapleDataTool.getIntConvert("info/consumeMP", item, 0) > 0) {
            flag = (short) (flag | 0x40);
        }
        if (MapleDataTool.getIntConvert("info/autoBuff", item, 0) > 0) {
            flag = (short) (flag | 0x200);
        }
        this.petFlagInfo.put(itemId, flag);
        return flag;
    }
    
    public boolean isCashItem(int itemId) {

        MapleData item = getItemData(itemId);
        if (item == null) {
            return false;
        }
        int pEntry;
        MapleData pData = item.getChildByPath("info/cash");
        if (pData == null) {
            return false;
        }
        try {
            pEntry = MapleDataTool.getInt(pData);
        } catch (Exception e) {
            return false;
        }
        return pEntry == 1;
    }
}
