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
package handling.channel.handler;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import client.inventory.IItem;
import client.inventory.Equip;
import client.MapleCharacter;
import client.SkillFactory;
import client.MapleClient;
import client.inventory.MapleInventoryType;
import constants.ItemConstants;
import constants.JobConstants;
import handling.MaplePacket;
import server.MakerRecipe;
import server.MakerRecipe.Material;
import server.MakerRecipe.Quest;
import server.MakerRecipe.Reward;
import server.MakerRecipes;
import server.Randomizer;
import server.MapleItemInformationProvider;
import server.MapleInventoryManipulator;
import tools.data.input.SeekableLittleEndianAccessor;
import tools.packet.InventoryPacket;
import tools.packet.MakerPacket;

/**
 * The Maker skill (強化合成). The client only lists what the player can make and
 * counts the materials itself, so a request that fails a check here is either a
 * client without the changes of the panel or a manipulated one. Every request
 * gets an answer, because the window is locked until one arrives.
 */
public class ItemMakerHandler {

    private static final int TROPHIES_PER_CRYSTAL = 100;

    public static final void itemMaker(final SeekableLittleEndianAccessor slea, final MapleClient c) {
        final MapleCharacter chr = c.getPlayer();
        if (chr == null) {
            return;
        }
        final String problem = switch (slea.readInt()) {
            case 1, 2 -> create(slea, c, chr);
            case 3 -> crystal(slea, c, chr);
            case 4 -> disassemble(slea, c, chr);
            default -> "這種製作方式不能使用。";
        };
        if (problem != null) {
            c.send(MakerPacket.failed());
            chr.dropMessage(1, problem);
        }
    }

    /** @return why it is not possible, or null */
    private static String create(final SeekableLittleEndianAccessor slea, final MapleClient c, final MapleCharacter chr) {
        final MapleItemInformationProvider ii = MapleItemInformationProvider.getInstance();
        final int target = slea.readInt();
        final boolean withCatalyst = slea.readByte() > 0;
        final int gemCount = slea.readInt();
        final MakerRecipe recipe = MakerRecipes.get(target);
        if (recipe == null) {
            return "這個道具目前不能製作。";
        }
        if (gemCount < 0 || gemCount > recipe.tuc() || withCatalyst && recipe.catalyst() == 0) {
            return "不能使用這樣的強化寶石或觸媒。";
        }
        final List<Integer> gems = new ArrayList<>();
        for (int i = 0; i < gemCount; i++) {
            final int gem = slea.readInt();
            if (ii.getItemMakeStats(gem) == null) {
                return "不能使用這樣的強化寶石或觸媒。";
            }
            gems.add(gem);
        }
        final String missing = missingCondition(chr, recipe);
        if (missing != null) {
            return missing;
        }

        // Together, because a gem or the catalyst can be a material as well
        final Map<Integer, Integer> needed = new LinkedHashMap<>();
        for (final Material material : recipe.materials()) {
            needed.merge(material.itemId(), material.count(), Integer::sum);
        }
        if (withCatalyst) {
            needed.merge(recipe.catalyst(), 1, Integer::sum);
        }
        gems.forEach(gem -> needed.merge(gem, 1, Integer::sum));
        for (final Map.Entry<Integer, Integer> item : needed.entrySet()) {
            if (!chr.haveItem(item.getKey(), item.getValue(), false, true)) {
                return "材料不足。";
            }
        }
        final int fee = recipe.fee(withCatalyst, gems);
        if (chr.getMeso() < fee) {
            return "楓幣不足。";
        }
        // Room for any of the rewards, otherwise a full inventory would decide which ones are possible
        if (recipe.rewards().isEmpty() ? !fits(c, target, recipe.quantity())
                : recipe.rewards().stream().anyMatch(reward -> !fits(c, reward.itemId(), reward.count()))) {
            return "背包空間不足，或這是只能擁有一個的道具。";
        }

        final Reward reward = recipe.totalWeight() > 0 ? recipe.reward(Randomizer.nextInt(recipe.totalWeight())) : null;
        final int item = reward == null ? target : reward.itemId();
        final int count = reward == null ? recipe.quantity() : reward.count();
        needed.forEach((id, number) -> MapleInventoryManipulator.removeById(
                c, ItemConstants.getInventoryType(id), id, number, false, false));
        chr.gainMeso(-fee, false);
        if (ItemConstants.getInventoryType(item) == MapleInventoryType.EQUIP) {
            for (int i = 0; i < count; i++) {
                final Equip equip = (Equip) ii.getEquipById(item);
                if (withCatalyst) {
                    ii.randomizeStats(equip);
                }
                for (final int gem : gems) {
                    addEnchantStats(ii.getItemMakeStats(gem), equip);
                }
                MapleInventoryManipulator.addbyItem(c, equip);
            }
        } else {
            MapleInventoryManipulator.addById(c, item, (short) count);
        }
        succeed(c, chr, MakerPacket.created(item, count, recipe.materials(), gems, withCatalyst ? recipe.catalyst() : 0, fee));
        return null;
    }

    /** What the client checks before it lists a recipe (0x829EEB). */
    private static String missingCondition(final MapleCharacter chr, final MakerRecipe recipe) {
        if (!recipe.allows(chr.getJob())) {
            return "你的職業不能製作這個道具。";
        }
        if (chr.getLevel() < recipe.reqLevel()) {
            return "等級不足，要 " + recipe.reqLevel() + " 等才能製作這個道具。";
        }
        if (chr.getSkillLevel(SkillFactory.getSkill(makerSkill(chr.getJob()))) < Math.max(1, recipe.skillLevel())) {
            return "強化合成的技能等級不足。";
        }
        if (recipe.reqItem() > 0 && !chr.haveItem(recipe.reqItem(), 1, false, true)) {
            return "要持有特定的道具才能製作這個道具。";
        }
        if (recipe.reqEquip() > 0 && chr.getInventory(MapleInventoryType.EQUIPPED).findById(recipe.reqEquip()) == null) {
            return "要穿戴特定的裝備才能製作這個道具。";
        }
        for (final Quest quest : recipe.quests()) {
            if (!MakerRecipe.questMatches(quest.state(), chr.getQuestStatus(quest.questId()))) {
                return "要先進行特定的任務才能製作這個道具。";
            }
        }
        return null;
    }

    private static boolean fits(final MapleClient c, final int item, final int count) {
        final MapleInventoryType type = ItemConstants.getInventoryType(item);
        return MapleInventoryManipulator.checkSpace(c, item, count, "")
                && (type != MapleInventoryType.EQUIP || c.getPlayer().getInventory(type).getNumFreeSlot() >= count);
    }

    private static String crystal(final SeekableLittleEndianAccessor slea, final MapleClient c, final MapleCharacter chr) {
        final int trophy = slea.readInt();
        final int crystal = crystalFor(MapleItemInformationProvider.getInstance().getItemMakeLevel(trophy));
        if (crystal == 0) {
            return "這個道具不能做成怪物結晶。";
        }
        if (!chr.haveItem(trophy, TROPHIES_PER_CRYSTAL, false, true)) {
            return "材料不足。";
        }
        if (!fits(c, crystal, 1)) {
            return "背包空間不足，或這是只能擁有一個的道具。";
        }
        MapleInventoryManipulator.removeById(c, MapleInventoryType.ETC, trophy, TROPHIES_PER_CRYSTAL, false, false);
        MapleInventoryManipulator.addById(c, crystal, (short) 1);
        succeed(c, chr, MakerPacket.crystal(crystal, trophy));
        return null;
    }

    private static String disassemble(final SeekableLittleEndianAccessor slea, final MapleClient c, final MapleCharacter chr) {
        final MapleItemInformationProvider ii = MapleItemInformationProvider.getInstance();
        final int itemId = slea.readInt();
        chr.updateTick(slea.readInt());
        final byte slot = (byte) slea.readInt();

        final IItem equip = chr.getInventory(MapleInventoryType.EQUIP).getItem(slot);
        if (equip == null || equip.getItemId() != itemId || equip.getQuantity() < 1) {
            return "找不到這件裝備。";
        }
        final int crystal = crystalFor(ii.getReqLevel(itemId));
        if (crystal == 0 || ii.isDropRestricted(itemId) || ii.isAccountShared(itemId)) {
            return "這件裝備不能分解。";
        }
        final int count = ItemConstants.isWeapon(itemId) || ItemConstants.isOverall(itemId)
                ? Randomizer.rand(5, 11) : Randomizer.rand(3, 7);
        if (!fits(c, crystal, count)) {
            return "背包空間不足，或這是只能擁有一個的道具。";
        }
        MapleInventoryManipulator.removeFromSlot(c, MapleInventoryType.EQUIP, slot, (byte) 1, false);
        MapleInventoryManipulator.addById(c, crystal, (short) count);
        succeed(c, chr, MakerPacket.disassembled(itemId, crystal, count));
        return null;
    }

    private static void succeed(final MapleClient c, final MapleCharacter chr, final MaplePacket result) {
        c.send(result);
        c.send(InventoryPacket.itemMaker_Success());
        chr.getMap().broadcastMessage(chr, InventoryPacket.itemMaker_Success_3rdParty(chr.getId()), false);
    }

    /** The monster crystal for the level of an equip or a monster, 0 below level 31. */
    private static int crystalFor(final int level) {
        if (level <= 30) {
            return 0;
        }
        return 4260000 + (level <= 50 ? 0 : Math.min(8, (level - 41) / 10));
    }

    private static final void addEnchantStats(final Map<String, Byte> stats, final Equip item) {
        short s = stats.get("incPAD");
        if (s != 0) {
            item.setWatk((short) (item.getWatk() + s));
        }
        s = stats.get("incMAD");
        if (s != 0) {
            item.setMatk((short) (item.getMatk() + s));
        }
        s = stats.get("incACC");
        if (s != 0) {
            item.setAcc((short) (item.getAcc() + s));
        }
        s = stats.get("incEVA");
        if (s != 0) {
            item.setAvoid((short) (item.getAvoid() + s));
        }
        s = stats.get("incSpeed");
        if (s != 0) {
            item.setSpeed((short) (item.getSpeed() + s));
        }
        s = stats.get("incJump");
        if (s != 0) {
            item.setJump((short) (item.getJump() + s));
        }
        s = stats.get("incMaxHP");
        if (s != 0) {
            item.setHp((short) (item.getHp() + s));
        }
        s = stats.get("incMaxMP");
        if (s != 0) {
            item.setMp((short) (item.getMp() + s));
        }
        s = stats.get("incSTR");
        if (s != 0) {
            item.setStr((short) (item.getStr() + s));
        }
        s = stats.get("incDEX");
        if (s != 0) {
            item.setDex((short) (item.getDex() + s));
        }
        s = stats.get("incINT");
        if (s != 0) {
            item.setInt((short) (item.getInt() + s));
        }
        s = stats.get("incLUK");
        if (s != 0) {
            item.setLuk((short) (item.getLuk() + s));
        }
        s = stats.get("randOption");
        if (s > 0) {
            final boolean success = Randomizer.nextBoolean();
            final int ma = item.getMatk(), wa = item.getWatk();
            if (wa > 0) {
                item.setWatk((short) (success ? (wa + s) : (wa - s)));
            }
            if (ma > 0) {
                item.setMatk((short) (success ? (ma + s) : (ma - s)));
            }
        }
        s = stats.get("randStat");
        if (s > 0) {
            final boolean success = Randomizer.nextBoolean();
            final int str = item.getStr(), dex = item.getDex(), luk = item.getLuk(), int_ = item.getInt();
            if (str > 0) {
                item.setStr((short) (success ? (str + s) : (str - s)));
            }
            if (dex > 0) {
                item.setDex((short) (success ? (dex + s) : (dex - s)));
            }
            if (int_ > 0) {
                item.setInt((short) (success ? (int_ + s) : (int_ - s)));
            }
            if (luk > 0) {
                item.setLuk((short) (success ? (luk + s) : (luk - s)));
            }
        }
    }

    private static int makerSkill(final int job) {
        if (JobConstants.isKOC(job)) {
            return 10001007;
        } else if (JobConstants.isAran(job)) {
            return 20001007;
        } else if (JobConstants.isEvan(job)) {
            return 20011007;
        } else if (JobConstants.isResist(job)) {
            return 30001007;
        }
        return 1007;
    }
}
