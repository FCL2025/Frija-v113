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

import java.awt.Point;
import java.util.ArrayList;
import java.util.List;

import client.ISkill;
import constants.ItemConstants;
import constants.JobConstants;
import client.inventory.IItem;
import client.MapleBuffStat;
import client.MapleCharacter;
import client.inventory.MapleInventoryType;
import client.PlayerStats;
import client.SkillFactory;
import client.anticheat.CheatTracker;
import client.anticheat.CheatingOffense;
import client.status.MonsterStatus;
import client.status.MonsterStatusEffect;
import java.util.Map;
import server.DamageCap;
import server.MapleStatEffect;
import server.Randomizer;
import server.Timer;
import server.life.Element;
import server.life.MapleMonster;
import server.life.MapleMonsterStats;
import server.maps.MapleMap;
import server.maps.MapleMapItem;
import server.maps.MapleMapObject;
import server.maps.MapleMapObjectType;
import tools.AttackPair;
import tools.Pair;
import tools.data.input.LittleEndianAccessor;
import tools.packet.CharacterPacket;
import tools.packet.MapPacket;

public class DamageParse {

    private final static int[] charges = {1211005, 1211006};
    private final static int[] VENOM_SKILLS = {4120005, 4220005, 4340001, 14110004};

    public static void applyAttack(final AttackInfo attack, final ISkill theSkill, final MapleCharacter player, int attackCount, final double maxDamagePerMonster, final MapleStatEffect effect, final AttackType attack_type) {
        if (!checkAttackPreconditions(attack, player, attackCount, effect)) {
            return;
        }
        long totDamage = 0;
        double absorbedHp = 0; // 吸血類技能從所有怪物吸收的 HP
        final MapleMap map = player.getMap();

        if (attack.skill == 4211006) { // meso explosion
            if (!explodeMesoDrops(attack, player, map)) {
                return;
            }
        }
        int fixeddmg;
        long totDamageToOneMonster = 0;
        long hpMob = 0;
        final PlayerStats stats = player.getStat();

        int CriticalDamage = stats.passive_sharpeye_percent();
        byte ShdowPartnerAttackPercentage = 0;
        if (attack_type == AttackType.RANGED_WITH_SHADOWPARTNER || attack_type == AttackType.NON_RANGED_WITH_MIRROR) {
            final MapleStatEffect shadowPartnerEffect;
            if (attack_type == AttackType.NON_RANGED_WITH_MIRROR) {
                shadowPartnerEffect = player.getStatForBuff(MapleBuffStat.MIRROR_IMAGE);
            } else {
                shadowPartnerEffect = player.getStatForBuff(MapleBuffStat.SHADOWPARTNER);
            }
            if (shadowPartnerEffect != null) {
                if (attack.skill != 0 && attack_type != AttackType.NON_RANGED_WITH_MIRROR) {
                    ShdowPartnerAttackPercentage = (byte) shadowPartnerEffect.getY();
                } else {
                    ShdowPartnerAttackPercentage = (byte) shadowPartnerEffect.getX();
                }
            }
            attackCount /= 2; // hack xD
        }
        resetAranComboOnSkill(player, attack);

        byte overallAttackCount; // Tracking of Shadow Partner additional damage.
        double maxDamagePerHit = 0;
        MapleMonster monster;
        MapleMonsterStats monsterstats;
        boolean Tempest;
        int d = 0;
        final boolean homingSkill = attack.skill == 5211006 || attack.skill == 5220011 || attack.skill == 22151002;
        final int oldLinkMid = player.getLinkMid();
        if (homingSkill) { // 沒打中時不能再標記一次舊的怪物
            player.setLinkMid(0);
        }
        
        for (final AttackPair oned : attack.allDamage) {
            monster = map.getMonsterByOid(oned.objectid);

            if (monster != null) {
                totDamageToOneMonster = 0;
                hpMob = monster.getHp();
                monsterstats = monster.getStats();
                fixeddmg = monsterstats.getFixedDamage();
                Tempest = monster.getStatusSourceID(MonsterStatus.FREEZE) == 21120006;

                if (!Tempest && !player.isGM()) {
                    if (!monster.isBuffed(MonsterStatus.DAMAGE_IMMUNITY) && !monster.isBuffed(MonsterStatus.WEAPON_IMMUNITY) && !monster.isBuffed(MonsterStatus.WEAPON_DAMAGE_REFLECT)) {
                        maxDamagePerHit = calculateMaxWeaponDamagePerHit(player, monster, attack, theSkill, effect, maxDamagePerMonster, CriticalDamage);
                    } else {
                        maxDamagePerHit = 1;
                    }
                }
                overallAttackCount = 0; // Tracking of Shadow Partner additional damage.
                long eachd;
                for (Pair<Long, Boolean> eachde : oned.attack) {
                    eachd = eachde.left;
                    overallAttackCount++;

                    if (overallAttackCount - 1 == attackCount) { // Is a Shadow partner hit so let's divide it once
                        maxDamagePerHit = (maxDamagePerHit / 100) * ShdowPartnerAttackPercentage;
                    }
                    if (fixeddmg != -1) {
                        if (monsterstats.getOnlyNoramlAttack()) {
                            eachd = attack.skill != 0 ? 0 : fixeddmg;
                        } else {
                            eachd = fixeddmg;
                        }
                    } else {
                        if (monsterstats.getOnlyNoramlAttack()) {
                            eachd = attack.skill != 0 ? 0 : Math.min(eachd, (long) maxDamagePerHit);  // Convert to server calculated damage
                        } else if (!player.isGM()) {
                            if (Tempest) { // Monster buffed with Tempest
                                if (eachd > monster.getMobMaxHp()) {
                                    eachd = monster.getMobMaxHp();
                                    player.getCheatTracker().registerOffense(CheatingOffense.HIGH_DAMAGE);
                                }
                            } else if (!monster.isBuffed(MonsterStatus.DAMAGE_IMMUNITY) && !monster.isBuffed(MonsterStatus.WEAPON_IMMUNITY) && !monster.isBuffed(MonsterStatus.WEAPON_DAMAGE_REFLECT)) {
                                final double hitLimit = maxDamagePerHit * barrageMultiplier(attack.skill, overallAttackCount);
                                if (eachd > hitLimit * 3) {
                                    player.getCheatTracker().registerOffense(CheatingOffense.HIGH_DAMAGE);
                                    if (eachd > hitLimit * 5) {
                                        eachd = (long) (hitLimit * 5); // Convert to server calculated damage
                                        player.getCheatTracker().registerOffense(CheatingOffense.HIGH_DAMAGE_2);
                                    }
                                }
                            } else {
                                if (eachd > maxDamagePerHit) {
                                    eachd = (long) (maxDamagePerHit);
                                }
                            }
                        }
                    }
                    if (fixeddmg == -1 && !Tempest && isCapped(attack.skill)) {
                        eachd = Math.min(eachd, DamageCap.get());
                    }
                    if (player == null) { // o_O
                        return;
                    }
                    if (player.getClient().getChannelServer().isAdminOnly()) {
                        player.dropMessage(-1, "Damage: " + eachd);
                    }
                    totDamageToOneMonster += eachd;
                    //force the miss even if they dont miss. popular wz edit
                    if (monster.getId() == 9300021 && player.getPyramidSubway() != null) { //miss
                        player.getPyramidSubway().onMiss(player);
                    }
                }
                if (totDamageToOneMonster > 0 && fixeddmg == -1 && !monsterstats.getOnlyNoramlAttack() && isMortalBlowKill(attack, monster, effect)) {
                    totDamageToOneMonster = Math.max(totDamageToOneMonster, hpMob);
                }
                totDamage += totDamageToOneMonster;
                player.checkMonsterAggro(monster);

                if (player.getPosition().distanceSq(monster.getPosition()) > 700000.0) { // 815^2 <-- the most ranged attack in the game is Flame Wheel at 815 range
                    player.getCheatTracker().registerOffense(CheatingOffense.ATTACK_FARAWAY_MONSTER); // , Double.toString(Math.sqrt(distance))
                }
                applyPickPocketIfBuffed(player, monster, oned, attack);

                if (totDamageToOneMonster > 0) {
                    if (attack.skill == 4201004 && effect != null) { // 在扣血之前，這一擊打死的怪物也偷得到
                        monster.handleSteal(player, effect);
                    }
                    if (attack.skill != 1221011) {
                        monster.damage(player, totDamageToOneMonster, true, attack.skill);
                    } else {
                        monster.damage(player, (monster.getStats().isBoss() ? rollHeavensHammerBossDamage(player, monster, attack, theSkill, effect, maxDamagePerMonster, CriticalDamage) : (monster.getHp() - 1)), true, attack.skill);
                    }
                    applyPostDamageRecovery(player, monster, stats, totDamage);
                    // effects
                    switch (attack.skill) {
                        case 4101005: //drain
                        case 5111004:  // Energy Drain
                        case 15111001: // 損人利己（閃雷悍將）
                        case 14101006:{ // Vampire
                            final int percent = attack.skill == 14101006 ? vampirePercent(player.getSkillLevel(theSkill)) : effect.getX();
                            absorbedHp += Math.min(monster.getMobMaxHp(), totDamageToOneMonster * (double) percent / 100.0);
                            break;
                        }
                        case 5211006:
                        case 22151002: //killer wing
                        case 5220011: {//homing
                            if (monster.isAlive()) {
                                player.setLinkMid(monster.getObjectId());
                            }
                            break;
                        }
                        case 5211004: { // 火焰噴射
                            if (effect != null && totDamageToOneMonster > 0) {
                                monster.applyStatus(player, new MonsterStatusEffect(MonsterStatus.BURN, DamageCap.encode(burnDamage(totDamageToOneMonster, getFlameMastery(player))), attack.skill, null, false), false, effect.getDuration() + d, false, d);
                            }
                            break;
                        }
                        case 1311005: { // Sacrifice
                            final long remainingHP = stats.getHp() - totDamage * effect.getX() / 100;
                            stats.setHp((int) Math.max(1, remainingHP));
                            break;
                        }
                        case 4301001:
                        case 4311002:
                        case 4311003:
                        case 4331000:
                        case 4331004:
                        case 4331005:
                        case 4341005:
                        case 4221007: // Boomerang Stab
                        case 4221001: // Assasinate
                        case 4211002: // Assulter
                        case 4201005: // Savage Blow
                        case 4001002: // Disorder
                        case 4001334: // Double Stab
                        case 4121007: // Triple Throw
                        case 4111005: // Avenger
                        case 4001344: // Lucky Seven
                        case 14001004: // 雙飛斬（暗夜行者）
                        case 14111002: // 風魔手裏劍（暗夜行者）
                        case 14111005: { // 三飛閃（暗夜行者）
                            applyVenomStacks(player, monster, attackCount, d);
                            break;
                        }
                        case 21101003: { // 強化連擊的身體攻擊
                            applyBodyPressureMonsterStatus(player, monster, d);
                            break;
                        }
                        default: //passives attack bonuses
                            break;
                    }
                    if (totDamageToOneMonster > 0) {
                        applyWeaponAndBuffMonsterStatus(player, monster, d);
                    }
                    if (effect != null && effect.getMonsterStati().size() > 0) {
                        if (effect.makeChanceResult()) {
                            int duration = effect.getDuration() + d;
                            if (attack.skill == 5211005) { // 瞬‧冰火連擊延長寒霜噴射的結冰 y 秒
                                final MapleStatEffect flameMastery = getFlameMastery(player);
                                duration += flameMastery == null ? 0 : flameMastery.getY() * 1000;
                            }
                            for (Map.Entry<MonsterStatus, Integer> z : effect.getMonsterStati().entrySet()) {
                                monster.applyStatus(player, new MonsterStatusEffect(z.getKey(), z.getValue(), theSkill.getId(), null, false), effect.isPoison(), duration , false , d );
                            }
                        }
                    }
                }
            }
            d+=113;
        }
        cancelDarksightAfterAttack(player); // 揮空也算攻擊
        if (absorbedHp >= 1) { // 整次攻擊只算一次，最多恢復最大 HP 的一半
            player.addHP((int) Math.min(absorbedHp, stats.getCurrentMaxHp() / 2));
        }
        if (player.getBuffedValue(MapleBuffStat.WIND_WALK) != null) { // 客戶端不會自己解除，揮空也算攻擊
            player.cancelEffectFromBuffStat(MapleBuffStat.WIND_WALK);
        }
        // 連環吸血：整次攻擊只算一次，最多恢復最大 HP 的 10%
        final MapleStatEffect comboDrain = player.getStatForBuff(MapleBuffStat.COMBO_DRAIN);
        if (comboDrain != null && totDamage > 0) {
            player.addHP((int) Math.min((double) totDamage * comboDrain.getX() / 100, stats.getCurrentMaxHp() / 10));
        }
        if (attack.skill == 4331003 && totDamageToOneMonster < hpMob) {
            return;
        }
        if (attack.skill != 0 && (attack.targets > 0 || (attack.skill != 4331003 && attack.skill != 4341002)) && attack.skill != 21101003 && attack.skill != 5110001 && attack.skill != 15100004 && attack.skill != 11101002 && attack.skill != 13101002 && attack.skill != 15111006 && !isAssassinateFinalHit(attack)) { // 15111006：閃光擊的追加攻擊，MP 在施放時就扣了
            effect.applyTo(player, attack.position);
        }
        if (homingSkill && player.getLinkMid() == 0) { // 沒有新的目標，舊的標記還在
            player.setLinkMid(oldLinkMid);
        }
        if (totDamage > 1) {
            final CheatTracker tracker = player.getCheatTracker();

            tracker.setAttacksWithoutHit(true);
            if (tracker.getAttacksWithoutHit() > 1000) {
                tracker.registerOffense(CheatingOffense.ATTACK_WITHOUT_GETTING_HIT, Integer.toString(tracker.getAttacksWithoutHit()));
            }
        }
    }

    /**
     * 致命箭的必殺：怪物的 HP 在 x% 以下時有 y% 機率，魔王除外。客戶端沒有這個效果，只送一般傷害。
     */
    private static boolean isMortalBlowKill(final AttackInfo attack, final MapleMonster monster, final MapleStatEffect effect) {
        if ((attack.skill != 3110001 && attack.skill != 3210001) || effect == null || monster.getStats().isBoss()) {
            return false;
        }
        if (monster.isBuffed(MonsterStatus.DAMAGE_IMMUNITY) || monster.isBuffed(MonsterStatus.WEAPON_IMMUNITY)) {
            return false;
        }
        return monster.getHp() * 100.0 <= (double) monster.getMobMaxHp() * effect.getX() && Randomizer.nextInt(100) < effect.getY();
    }

    /**
     * 照客戶端 CalcDamage::PDamage（0x790F48）的順序算出的最大傷害：先扣防禦再乘殺傷力，
     * 而且會心的 % 是加在殺傷力上。殺傷力低於 100% 時，會比先乘殺傷力的算法高出好幾倍。
     *
     * @param maxDamage 已經乘過殺傷力、還沒扣防禦的最大傷害
     * @param skillPercent 技能的殺傷力 %
     * @param defense 怪物的物理防禦力
     * @param critical 會心一擊增加的 %
     */
    static double clientMaxDamage(final double maxDamage, final double skillPercent, final double defense, final double critical) {
        return (maxDamage * 100.0 / skillPercent - defense * 0.5) * (skillPercent + critical) / 100.0;
    }

    /**
     * 鬼神之擊對魔王的傷害。客戶端每一擊只送 1，一般怪是剩下 1 HP，魔王則由這裡照技能的殺傷力計算。
     */
    private static long rollHeavensHammerBossDamage(final MapleCharacter player, final MapleMonster monster, final AttackInfo attack, final ISkill theSkill, final MapleStatEffect effect, final double maxDamagePerMonster, final int criticalDamage) {
        if (monster.isBuffed(MonsterStatus.DAMAGE_IMMUNITY) || monster.isBuffed(MonsterStatus.WEAPON_IMMUNITY) || monster.isBuffed(MonsterStatus.WEAPON_DAMAGE_REFLECT)) {
            return 1;
        }
        final double max = calculateMaxWeaponDamagePerHit(player, monster, attack, theSkill, effect, maxDamagePerMonster, criticalDamage);
        final double mastery = (player.getStat().passive_mastery() * 5 + 10) / 100.0;
        return Math.max(1, (long) (max * (mastery + Math.random() * (1.0 - mastery))));
    }

    private static boolean checkAttackPreconditions(final AttackInfo attack, final MapleCharacter player, final int attackCount, final MapleStatEffect effect) {
        if (!player.isAlive()) {
            player.getCheatTracker().registerOffense(CheatingOffense.ATTACKING_WHILE_DEAD);
            return false;
        }
        if (attack.real) {
            player.getCheatTracker().checkAttack(attack.skill, attack.lastAttackTickCount);
        }
        if (attack.skill != 0) {
            if (effect == null) {
                player.getClient().send(CharacterPacket.enableActions());
                return false;
            }
            if (JobConstants.isMulungSkill(attack.skill)) {
                if (player.getMapId() / 10000 != 92502) {
                    return false;
                } else {
                    player.mulung_EnergyModify(false);
                }
            }
            if (JobConstants.isPyramidSkill(attack.skill)) {
                if (player.getMapId() / 1000000 != 926) {
                    return false;
                } else {
                    if (player.getPyramidSubway() == null || !player.getPyramidSubway().onSkillUse(player)) {
                        return false;
                    }
                }
            }
            if (attack.targets > effect.getMobCount()) { // Must be done here, since NPE with normal atk
                player.getCheatTracker().registerOffense(CheatingOffense.MISMATCHING_BULLETCOUNT);
                return false;
            }
        }
        if (attack.hits > attackCount) {
            if (attack.skill != 4211006) {
                player.getCheatTracker().registerOffense(CheatingOffense.MISMATCHING_BULLETCOUNT);
                return false;
            }
        }
        if (attack.hits > 0 && attack.targets > 0) {
            // Don't ever do this. it's too expensive.
            if (!player.getStat().checkEquipDurabilitys(player, -1)) { //i guess this is how it works ?
                player.dropMessage(5, "An item has run out of durability but has no inventory room to go to.");
                return false;
            } //lol
        }
        return true;
    }

    private static boolean explodeMesoDrops(final AttackInfo attack, final MapleCharacter player, final MapleMap map) {
        for (AttackPair oned : attack.allDamage) {
            if (oned.attack != null) {
                continue;
            }
            final MapleMapObject mapobject = map.getMapObject(oned.objectid, MapleMapObjectType.ITEM);

            if (mapobject != null) {
                final MapleMapItem mapitem = (MapleMapItem) mapobject;
                mapitem.getLock().lock();
                try {
                    if (mapitem.getMeso() > 0) {
                        if (mapitem.isPickedUp()) {
                            return false;
                        }
                        map.removeMapObject(mapitem);
                        map.broadcastMessage(MapPacket.explodeDrop(mapitem.getObjectId()));
                        mapitem.setPickedUp(true);
                    } else {
                        player.getCheatTracker().registerOffense(CheatingOffense.ETC_EXPLOSION);
                        return false;
                    }
                } finally {
                    mapitem.getLock().unlock();
                }
            } else {
                player.getCheatTracker().registerOffense(CheatingOffense.EXPLODING_NONEXISTANT);
                return false; // etc explosion, exploding nonexistant things, etc.
            }
        }
        return true;
    }

    private static void resetAranComboOnSkill(final MapleCharacter player, final AttackInfo attack) {
        //combo reset 
        switch(attack.skill){
            case 21100004:
            case 21110004:
            case 21120006:
                player.setLastCombo(System.currentTimeMillis());
                player.setCombo((short)0);
                break;
        }
    }

    private static void applyPickPocketIfBuffed(final MapleCharacter player, final MapleMonster monster, final AttackPair oned, final AttackInfo attack) {
        // pickpocket
        if (player.getBuffedValue(MapleBuffStat.PICKPOCKET) != null) {
            switch (attack.skill) {
                case 0:
                case 4001334:
                case 4201004:
                case 4201005:
                case 4211002:
                case 4211004:
                case 4221001:
                case 4221003:
                case 4221007:
                    handlePickPocket(player, monster, oned);
                    break;
            }
        }
    }

    private static void cancelDarksightAfterAttack(final MapleCharacter player) {
        final MapleStatEffect ds = player.getStatForBuff(MapleBuffStat.DARKSIGHT);
        if (ds != null && !player.isGM()) {
            if (ds.getSourceId() != 4330001 || !ds.makeChanceResult()) {
                player.cancelEffectFromBuffStat(MapleBuffStat.DARKSIGHT);
            }
        }
    }

    private static void applyPostDamageRecovery(final MapleCharacter player, final MapleMonster monster, final PlayerStats stats, final long totDamage) {
        if (monster.isBuffed(MonsterStatus.WEAPON_DAMAGE_REFLECT)) { //test
            player.addHP(-(7000 + Randomizer.nextInt(8000))); //this is what it seems to be?
        }
        if (stats.hpRecoverProp > 0) {
            if (Randomizer.nextInt(100) <= stats.hpRecoverProp) {//i think its out of 100, anyway
                player.healHP(stats.hpRecover);
            }
        }
        if (stats.mpRecoverProp > 0) {
            if (Randomizer.nextInt(100) <= stats.mpRecoverProp) {//i think its out of 100, anyway
                player.healMP(stats.mpRecover);
            }
        }
    }

    private static void applyVenomStacks(final MapleCharacter player, final MapleMonster monster, final int attackCount, final int d) {
        for (final int skillId : VENOM_SKILLS) {
            final ISkill skill = SkillFactory.getSkill(skillId);
            final int level = player.getSkillLevel(skill);
            if (level <= 0) {
                continue;
            }
            final MapleStatEffect venomEffect = skill.getEffect(level);
            for (int i = 0; i < attackCount; i++) {
                if (venomEffect.makeChanceResult() && monster.getVenomMulti() < 3) {
                    monster.setVenomMulti((byte) (monster.getVenomMulti() + 1));
                    monster.applyStatus(player, new MonsterStatusEffect(MonsterStatus.POISON, 1, skillId, null, false), false, venomEffect.getDuration() + d, true);
                }
            }
            return;
        }
    }

    /**
     * 致命暗殺是兩個封包：先 3 擊，再單獨送最後 1 擊。
     */
    private static boolean isAssassinateFinalHit(final AttackInfo attack) {
        return attack.skill == 4221001 && attack.hits == 1;
    }

    /**
     * 致命暗殺依隱身的時間累積殺傷力，客戶端（0x793223）乘的是 min(隱身秒數, time) / 3 + 1，取整數。
     * 伺服器不知道客戶端從何時起算，所以用最高的倍率當上限。
     */
    static int assassinateMultiplier(final int seconds) {
        return seconds / 3 + 1;
    }

    /**
     * 楓幣護盾擋下的傷害，和客戶端（0x795173）相同：傷害的一半，楓幣不夠時只擋付得起的部分。
     */
    static int mesoGuarded(final int damage, final int mesoPercent, final int meso) {
        final int half = damage / 2;
        return meso >= (long) half * mesoPercent / 100 ? half : (int) (meso * 100L / mesoPercent);
    }

    /**
     * 楓幣攻擊（4111004）每次消耗的楓幣，說明是 40 + 10 * 等級到 200 + 20 * 等級，平均正好是 WZ 的 moneyCon。
     *
     * @param roll 0（含）到 1（不含）
     */
    static int shadowMesoCost(final int skillLevel, final double roll) {
        final int min = 40 + 10 * skillLevel;
        final int max = 200 + 20 * skillLevel;
        return min + (int) (roll * (max - min + 1));
    }

    /**
     * 吸血（14101006）恢復傷害的 %。說明是 1～4%，WZ 的 x 是 4～10%，照說明。
     */
    static int vampirePercent(final int skillLevel) {
        return (skillLevel + 4) / 5;
    }

    private static void applyBodyPressureMonsterStatus(final MapleCharacter player, final MapleMonster monster, final int d) {
        final MapleStatEffect eff = player.getStatForBuff(MapleBuffStat.BODY_PRESSURE);
        if (eff != null && !monster.getStats().isBoss() && !monster.isBuffed(MonsterStatus.NEUTRALISE) && eff.makeChanceResult()) {
            monster.applyStatus(player, new MonsterStatusEffect(MonsterStatus.NEUTRALISE, 1, eff.getSourceId(), null, false), false, eff.getX() * 1000 + d, false);
        }
    }

    private static void applyWeaponAndBuffMonsterStatus(final MapleCharacter player, final MapleMonster monster, final int d) {
        IItem weapon_ = player.getInventory(MapleInventoryType.EQUIPPED).getItem((byte) -11);
        if (weapon_ != null) {
            MonsterStatus stat = ItemConstants.getStatFromWeapon(weapon_.getItemId()); //10001 = acc/darkness. 10005 = speed/slow.
            if (stat != null && Randomizer.nextInt(100) < ItemConstants.getStatChance()) {
                final MonsterStatusEffect monsterStatusEffect = new MonsterStatusEffect(stat, ItemConstants.getXForStat(stat), ItemConstants.getSkillForStat(stat), null, false);
                monster.applyStatus(player, monsterStatusEffect, false, 10000 + d , false, false);
            }
        }

        if (player.getBuffedValue(MapleBuffStat.BLIND) != null) {
            final MapleStatEffect eff = player.getStatForBuff(MapleBuffStat.BLIND);

            if (eff.makeChanceResult()) {
                final MonsterStatusEffect monsterStatusEffect = new MonsterStatusEffect(MonsterStatus.DARKNESS, eff.getX(), eff.getSourceId(), null, false);
                monster.applyStatus(player, monsterStatusEffect, false, eff.getY() * 1000 + d , false);
            }

        }
        if (player.getBuffedValue(MapleBuffStat.HAMSTRING) != null) {
            final ISkill skill = SkillFactory.getSkill(3121007);
            final MapleStatEffect eff = skill.getEffect(player.getSkillLevel(skill));

            if (eff.makeChanceResult()) {
                final MonsterStatusEffect monsterStatusEffect = new MonsterStatusEffect(MonsterStatus.SPEED, eff.getX(), 3121007, null, false);
                monster.applyStatus(player, monsterStatusEffect, false, eff.getY() * 1000 + d , false);
            }
        }
        final MapleStatEffect weaponCharge = player.getStatForBuff(MapleBuffStat.WK_CHARGE);
        if (weaponCharge != null && weaponCharge.getSourceId() == 21111005 && !monster.getStats().isBoss()) { // 寒冰屬性，普通攻擊也算
            monster.applyStatus(player, new MonsterStatusEffect(MonsterStatus.SPEED, weaponCharge.getX(), weaponCharge.getSourceId(), null, false), false, weaponCharge.getY() * 1000 + d, false);
        }
        if (player.getJob() == 121 || player.getJob() == 122) { // WHITEKNIGHT, PALADIN
            for (int charge : charges) {
                final ISkill skill = SkillFactory.getSkill(charge);
                if (player.isBuffFrom(MapleBuffStat.WK_CHARGE, skill)) {
                    final MonsterStatusEffect monsterStatusEffect = new MonsterStatusEffect(MonsterStatus.FREEZE, 1, charge, null, false);
                    monster.applyStatus(player, monsterStatusEffect, false, skill.getEffect(player.getSkillLevel(skill)).getY() * 2000  + d , false);
                    break;
                }
            }
        }
    }

    public static final void applyAttackMagic(final AttackInfo attack, final ISkill theSkill, final MapleCharacter player, final MapleStatEffect effect) {
        if (!player.isAlive()) {
            player.getCheatTracker().registerOffense(CheatingOffense.ATTACKING_WHILE_DEAD);
            return;
        }
        if (attack.real) {
            player.getCheatTracker().checkAttack(attack.skill, attack.lastAttackTickCount);
        }
// D9：以下幾段被註解掉的都是「其他版本的傷害公式與蓄力技處理」，是逆向出來的筆記，
// 刪掉就再也回不來，所以保留。它們都不是「忘了打開的功能」。
//	if (attack.skill != 2301002) { // heal is both an attack and a special move (healing) so we'll let the whole applying magic live in the special move part
//	    effect.applyTo(player);
//	}
        if (attack.hits > effect.getAttackCount() || attack.targets > effect.getMobCount()) {
            player.getCheatTracker().registerOffense(CheatingOffense.MISMATCHING_BULLETCOUNT);
            return;
        }
        if (attack.hits > 0 && attack.targets > 0) {
            if (!player.getStat().checkEquipDurabilitys(player, -1)) { //i guess this is how it works ?
                player.dropMessage(5, "An item has run out of durability but has no inventory room to go to.");
                return;
            } //lol
        }
        if (JobConstants.isMulungSkill(attack.skill)) {
            if (player.getMapId() / 10000 != 92502) {
                return;
            } else {
                player.mulung_EnergyModify(false);
            }
        }
        if (JobConstants.isPyramidSkill(attack.skill)) {
            if (player.getMapId() / 1000000 != 926) {
                return;
            } else {
                if (player.getPyramidSubway() == null || !player.getPyramidSubway().onSkillUse(player)) {
                    return;
                }
            }
        }
        final PlayerStats stats = player.getStat();
// D9：最小傷害在本樹沒有用到，只算最大值。逆向筆記，見上面 applyAttack 的說明。
//	double minDamagePerHit;
        double maxDamagePerHit;
        if (attack.skill == 2301002) {
            // 與客戶端的 CalcDamage::MDamage 相同（0x793D21），只打一隻時最高；不低於原本固定的 30000
            maxDamagePerHit = Math.max(30000, (stats.getTotalInt() * 1.2 + stats.getTotalLuk()) * 1.3
                    * effect.getHp() / 100.0 * stats.getTotalMagic() * 0.005);
        } else if (attack.skill == 1000 || attack.skill == 10001000 || attack.skill == 20001000 || attack.skill == 20011000 || attack.skill == 30001000) {
            maxDamagePerHit = 40;
        } else if (JobConstants.isPyramidSkill(attack.skill)) {
            maxDamagePerHit = 1;
        } else {
            // 與客戶端的 CalcDamage::MDamage 相同（0x793E33）：平方的是魔力，不是技能的攻擊力
            final int magic = stats.getTotalMagic();
            final double v75 = magic * 0.058;
// D9：最小傷害公式（含精通項），下面那行是實際採用的最大傷害公式。
//	    minDamagePerHit = effect.getMatk() * (stats.getTotalInt() * 0.5 + (v75 * v75) + (effect.getMastery() * 0.9 * magic) * 3.3) / 100;
            maxDamagePerHit = effect.getMatk() * (stats.getTotalInt() * 0.5 + (v75 * v75) + magic * 3.3) / 100;
            final MapleStatEffect amp = MapleStatEffect.getElementalAmp(player, attack.skill);
            if (amp != null) {
                maxDamagePerHit *= amp.getY() / 100.0;
            }
        }
        maxDamagePerHit *= 1.04; // Avoid any errors for now

        final Element element = player.getBuffedValue(MapleBuffStat.ELEMENT_RESET) != null ? Element.NEUTRAL : theSkill.getElement();

        double MaxDamagePerHit = 0;
        int fixeddmg;
        long totDamageToOneMonster, totDamage = 0;
        byte overallAttackCount;
        boolean Tempest;
        MapleMonsterStats monsterstats;
        int CriticalDamage = stats.passive_sharpeye_percent();
        final ISkill eaterSkill = SkillFactory.getSkill(JobConstants.getMPEaterForJob(player.getJob()));
        final int eaterLevel = player.getSkillLevel(eaterSkill);

        final MapleMap map = player.getMap();

        int d = 0;
        for (final AttackPair oned : attack.allDamage) {
            final MapleMonster monster = map.getMonsterByOid(oned.objectid);

            if (monster != null) {
                Tempest = monster.getStatusSourceID(MonsterStatus.FREEZE) == 21120006 && !monster.getStats().isBoss();
                totDamageToOneMonster = 0;
                monsterstats = monster.getStats();
                fixeddmg = monsterstats.getFixedDamage();
                if (!Tempest && !player.isGM()) {
                    if (!monster.isBuffed(MonsterStatus.DAMAGE_IMMUNITY) && !monster.isBuffed(MonsterStatus.MAGIC_IMMUNITY) && !monster.isBuffed(MonsterStatus.MAGIC_DAMAGE_REFLECT)) {
                        MaxDamagePerHit = calculateMaxMagicDamagePerHit(player, theSkill, monster, monsterstats, stats, element, CriticalDamage, maxDamagePerHit);
                    } else {
                        MaxDamagePerHit = 1;
                    }
                }
                overallAttackCount = 0;
                long eachd;
                for (Pair<Long, Boolean> eachde : oned.attack) {
                    eachd = eachde.left;
                    overallAttackCount++;
                    if (fixeddmg != -1) {
                        eachd = monsterstats.getOnlyNoramlAttack() ? 0 : fixeddmg; // Magic is always not a normal attack
                    } else {
                        if (monsterstats.getOnlyNoramlAttack()) {
                            eachd = 0; // Magic is always not a normal attack
                        } else if (!player.isGM()) {

                            if (Tempest) { // Buffed with Tempest
                                // In special case such as Chain lightning, the damage will be reduced from the maxMP.
                                if (eachd > monster.getMobMaxHp()) {
                                    eachd = monster.getMobMaxHp();
                                    player.getCheatTracker().registerOffense(CheatingOffense.HIGH_DAMAGE_MAGIC);
                                }
                            } else if (!monster.isBuffed(MonsterStatus.DAMAGE_IMMUNITY) && !monster.isBuffed(MonsterStatus.MAGIC_IMMUNITY) && !monster.isBuffed(MonsterStatus.MAGIC_DAMAGE_REFLECT)) {
                                // MaxDamagePerHit 才有算進屬性弱點、屬性長杖與會心之眼；記滿 100 次會自動封號
                                if (eachd > Math.max(maxDamagePerHit, MaxDamagePerHit) * 2) {
                                    player.getCheatTracker().registerOffense(CheatingOffense.HIGH_DAMAGE_MAGIC);
                                    if (eachd > MaxDamagePerHit * 3) {
                                        eachd = (long) (MaxDamagePerHit * 3); // Convert to server calculated damage
                                        player.getCheatTracker().registerOffense(CheatingOffense.HIGH_DAMAGE_MAGIC_2);
                                    }
                                }
                            } else {
                                if (eachd > maxDamagePerHit) {
                                    eachd = (long) (maxDamagePerHit);
                                }
                            }
                        }
                        if (!Tempest) {
                            eachd = Math.min(eachd, DamageCap.get());
                        }
                    }
                    totDamageToOneMonster += eachd;
                }
                totDamage += totDamageToOneMonster;
                player.checkMonsterAggro(monster);

                if (player.getPosition().distanceSq(monster.getPosition()) > 700000.0) { // 600^2, 550 is approximatly the range of ultis
                    player.getCheatTracker().registerOffense(CheatingOffense.ATTACK_FARAWAY_MONSTER);
                }
                if (attack.skill == 2301002 && !monsterstats.getUndead()) {
                    player.getCheatTracker().registerOffense(CheatingOffense.HEAL_ATTACKING_UNDEAD);
                    return;
                }

                if (totDamageToOneMonster > 0) {
                    monster.damage(player, totDamageToOneMonster, true, attack.skill);
                    if (monster.isBuffed(MonsterStatus.MAGIC_DAMAGE_REFLECT)) { //test
                        player.addHP(-(7000 + Randomizer.nextInt(8000))); //this is what it seems to be?
                    }
                    // effects
                    if (effect != null && effect.getMonsterStati().size() > 0) {
                        if (effect.makeChanceResult()) {
                            for (Map.Entry<MonsterStatus, Integer> z : effect.getMonsterStati().entrySet()) {
                                monster.applyStatus(player, new MonsterStatusEffect(z.getKey(), z.getValue(), theSkill.getId(), null, false), effect.isPoison(), effect.getDuration() + d , false , d );
                            }
                        }
                    }
                    if (eaterLevel > 0) {
                        eaterSkill.getEffect(eaterLevel).applyPassive(player, monster);
                    }
                }
            }
            d+=113;
        }
        if (attack.skill != 2301002) {
            effect.applyTo(player);
        }

        if (totDamage > 1) {
            final CheatTracker tracker = player.getCheatTracker();
            tracker.setAttacksWithoutHit(true);

            if (tracker.getAttacksWithoutHit() > 1000) {
                tracker.registerOffense(CheatingOffense.ATTACK_WITHOUT_GETTING_HIT, Integer.toString(tracker.getAttacksWithoutHit()));
            }
        }
    }

    private static final double calculateMaxMagicDamagePerHit(final MapleCharacter chr, final ISkill skill, final MapleMonster monster, final MapleMonsterStats mobstats, final PlayerStats stats, final Element elem, final Integer sharpEye, final double maxDamagePerMonster) {
        final int dLevel = Math.max(mobstats.getLevel() - chr.getLevel(), 0);
        final int Accuracy = (int) (Math.floor((stats.getTotalInt() / 10.0)) + Math.floor((stats.getTotalLuk() / 10.0)));
        final int MinAccuracy = mobstats.getEva() * (dLevel * 2 + 51) / 120;
        // FullAccuracy = Avoid * (dLevel * 2 + 51) / 50

        if (MinAccuracy > Accuracy && skill.getId() != 1000 && skill.getId() != 10001000 && skill.getId() != 20001000 && skill.getId() != 20011000 && skill.getId() != 30001000 && !JobConstants.isPyramidSkill(skill.getId())) { // miss :P or HACK :O
            return 0;
        }
        double elemMaxDamagePerMob = elementalMaxDamage(monster, elem, maxDamagePerMonster, stats);
        // 合擊有兩種屬性，自然力重置沒滿級時仍保留一部分屬性，所以取可能的最大值
        final Element[] others = switch (skill.getId()) {
            case 2111006 -> new Element[]{Element.FIRE, Element.POISON};
            case 2211006 -> new Element[]{Element.ICE, Element.LIGHTING};
            default -> new Element[]{skill.getElement()};
        };
        for (final Element other : others) {
            elemMaxDamagePerMob = Math.max(elemMaxDamagePerMob, elementalMaxDamage(monster, other, maxDamagePerMonster, stats));
        }
        // Calculate monster magic def
        // Min damage = (MIN before defense) - MDEF*.6
        // Max damage = (MAX before defense) - MDEF*.5
        elemMaxDamagePerMob -= mobstats.getMagicDefense() * 0.5;
        // Calculate Sharp eye bonus
        elemMaxDamagePerMob += (elemMaxDamagePerMob / 100) * sharpEye;
// D9：蓄力技的傷害加成公式；本樹改用下面那條 getKeyDownSkill_Time() == 0 的判斷。
//	if (skill.isChargeSkill()) {
//	    elemMaxDamagePerMob = (float) ((90 * ((System.currentTimeMillis() - chr.getKeyDownSkill_Time()) / 1000) + 10) * elemMaxDamagePerMob * 0.01);
//	}
//      if (skill.isChargeSkill() && chr.getKeyDownSkill_Time() == 0) {
//          return 1;
//      }
        elemMaxDamagePerMob += (elemMaxDamagePerMob * (mobstats.isBoss() ? stats.bossdam_r : stats.dam_r)) / 100;
        switch (skill.getId()) {
            case 1000:
            case 10001000:
            case 20001000:
            case 20011000:
            case 30001000:
                elemMaxDamagePerMob = 40;
                break;
            case 1020:
            case 10001020:
            case 20001020:
            case 20011020:
            case 30001020:
                elemMaxDamagePerMob = 1;
                break;
        }
        if (elemMaxDamagePerMob > DamageCap.get()) {
            elemMaxDamagePerMob = DamageCap.get();
        } else if (elemMaxDamagePerMob < 0) {
            elemMaxDamagePerMob = 1;
        }
        return elemMaxDamagePerMob;
    }

    private static double elementalMaxDamage(final MapleMonster monster, final Element elem, final double maxDamage, final PlayerStats stats) {
        return switch (monster.getEffectiveness(elem)) {
            case IMMUNE -> 1;
            case NORMAL -> elementalStaffAttackBonus(elem, maxDamage, stats);
            case WEAK -> elementalStaffAttackBonus(elem, maxDamage * 1.5, stats);
            case STRONG -> elementalStaffAttackBonus(elem, maxDamage * 0.5, stats);
        };
    }

    private static final double elementalStaffAttackBonus(final Element elem, double elemMaxDamagePerMob, final PlayerStats stats) {
        switch (elem) {
            case FIRE:
                return (elemMaxDamagePerMob / 100) * stats.element_fire;
            case ICE:
                return (elemMaxDamagePerMob / 100) * stats.element_ice;
            case LIGHTING:
                return (elemMaxDamagePerMob / 100) * stats.element_light;
            case POISON:
                return (elemMaxDamagePerMob / 100) * stats.element_psn;
            default:
                return (elemMaxDamagePerMob / 100) * stats.def;
        }
    }

    private static void handlePickPocket(final MapleCharacter player, final MapleMonster mob, AttackPair oned) {
        final int maxmeso = player.getBuffedValue(MapleBuffStat.PICKPOCKET).intValue();
        final ISkill skill = SkillFactory.getSkill(4211003);
        final MapleStatEffect s = skill.getEffect(player.getSkillLevel(skill));

        for (final Pair<Long, Boolean> eachde : oned.attack) {
            final long eachd = eachde.left;
            if (eachd > 0 && s.makeChanceResult()) {

                Timer.MAP.schedule(() -> {
                    player.getMap().spawnMesoDrop(Math.min((int) Math.max(((double) eachd / (double) 20000) * (double) maxmeso, (double) 1), maxmeso), new Point((int) (mob.getPosition().getX() + Randomizer.nextInt(100) - 50), (int) (mob.getPosition().getY())), mob, player, true, (byte) 0);
                }, 100);
            }
        }
    }

    /**
     * 楓幣炸彈與一擊必殺類的技能不受傷害上限限制，它們的最大值在
     * {@link #calculateMaxWeaponDamagePerHit} 另外決定。
     */
    private static boolean isCapped(final int skill) {
        return switch (skill) {
            case 4211006, 3221007, 4331003, 1009, 10001009, 20001009, 20011009, 30001009 -> false;
            default -> true;
        };
    }

    private static double calculateMaxWeaponDamagePerHit(final MapleCharacter player, final MapleMonster monster, final AttackInfo attack, final ISkill theSkill, final MapleStatEffect attackEffect, double maximumDamageToMonster, final Integer CriticalDamagePercent) {
        if (player.getMapId() / 1000000 == 914) { //aran
            return DamageCap.get();
        }
        if (attack.skill == 3221007) { // 必殺狙擊：客戶端對任何怪物都送 199999 減亂數，不看防禦，也不隨傷害上限改變
            return 199999;
        }
        final double skillMaxDamage = maximumDamageToMonster;
        List<Element> elements = new ArrayList<>();
        boolean defined = false;
        if (theSkill != null) {
            elements.add(theSkill.getElement());

            switch (theSkill.getId()) {
                case 3001004:
                case 33101001:
                    defined = true; //can go past the cap of the formula, see isCapped
                    break;
                case 1000:
                case 10001000:
                case 20001000:
                case 20011000:
                case 30001000:
                    maximumDamageToMonster = 40;
                    defined = true;
                    break;
                case 1020:
                case 10001020:
                case 20001020:
                case 20011020:
                case 30001020:
                    maximumDamageToMonster = 1;
                    defined = true;
                    break;
                case 4331003: //Owl Spirit
                    maximumDamageToMonster = (monster.getStats().isBoss() ? DamageCap.get() : monster.getHp());
                    defined = true;
                    break;
                case 1221011://Heavens Hammer
                    if (!monster.getStats().isBoss()) { // 對魔王照一般公式，見 rollHeavensHammerBossDamage
                        maximumDamageToMonster = monster.getHp() - 1;
                        defined = true;
                    }
                    break;
                case 4211006: // Meso Explosion
                    maximumDamageToMonster = 750000;
                    defined = true;
                    break;
                case 1009: // Bamboo Trust
                case 10001009:
                case 20001009:
                case 20011009:
                case 30001009:
                    defined = true;
                    maximumDamageToMonster = (monster.getStats().isBoss() ? monster.getMobMaxHp() / 30 * 100 : monster.getMobMaxHp());
                    break;
            }
        }
        if (player.getBuffedValue(MapleBuffStat.WK_CHARGE) != null) {
            int chargeSkillId = player.getBuffSource(MapleBuffStat.WK_CHARGE);

            switch (chargeSkillId) {
                case 1211003:
                case 1211004:
                    elements.add(Element.FIRE);
                    break;
                case 1211005:
                case 1211006:
                case 21111005:
                    elements.add(Element.ICE);
                    break;
                case 1211007:
                case 1211008:
                case 15101006:
                    elements.add(Element.LIGHTING);
                    break;
                case 1221003:
                case 1221004:
                case 11111007:
                    elements.add(Element.HOLY);
                    break;
                case 12101005:
                    elements.clear(); //neutral
                    break;
            }
        }
        if (player.getBuffedValue(MapleBuffStat.LIGHTNING_CHARGE) != null) {
            elements.add(Element.LIGHTING);
        }
        double elementalMaxDamagePerMonster = maximumDamageToMonster;
        if (elements.size() > 0) {
            double elementalEffect;

            switch (attack.skill) {
                case 3211003:
                case 3111003: // inferno and blizzard
                    elementalEffect = attackEffect.getX() / 200.0;
                    break;
                default:
                    elementalEffect = 0.5;
                    break;
            }
            for (Element element : elements) {
                switch (monster.getEffectiveness(element)) {
                    case IMMUNE:
                        elementalMaxDamagePerMonster = 1;
                        break;
                    case WEAK:
                        elementalMaxDamagePerMonster *= (1.0 + elementalEffect);
                        break;
                    case STRONG:
                        elementalMaxDamagePerMonster *= (1.0 - elementalEffect);
                        break;
                    default:
                        break; //normal nothing
                }
            }
        }
        // Calculate mob def
        final short moblevel = monster.getStats().getLevel();
        final short d = moblevel > player.getLevel() ? (short) (moblevel - player.getLevel()) : 0;
        final double beforeDefense = elementalMaxDamagePerMonster * (1 - 0.01 * d);
        elementalMaxDamagePerMonster = beforeDefense - monster.getStats().getPhysicalDefense() * 0.5;

        // Calculate passive bonuses + Sharp Eye
        elementalMaxDamagePerMonster += (elementalMaxDamagePerMonster / 100.0) * CriticalDamagePercent;

        // 兩種算法取大的，正常的傷害才不會被當成外掛。會心之眼在客戶端加的是整個 y（140），不是超過 100 的部分
        final double skillPercent = attackEffect == null ? 100 : (attack.skill == 3101005 ? attackEffect.getX() : getDamagePercent(player, attack.skill, attackEffect));
        if (maximumDamageToMonster == skillMaxDamage && skillPercent > 0 && attack.skill != 1221011) {
            double critical = CriticalDamagePercent + (player.getBuffedValue(MapleBuffStat.SHARP_EYES) != null ? 100 : 0);
            if (attack.skill == 4221001) {
                critical += Math.max(0, attackEffect.getCriticalDamage() - 100);
            }
            elementalMaxDamagePerMonster = Math.max(elementalMaxDamagePerMonster, clientMaxDamage(beforeDefense, skillPercent, monster.getStats().getPhysicalDefense(), critical));
        }
        if (attack.skill == 4221001 && attackEffect != null) {
            elementalMaxDamagePerMonster *= assassinateMultiplier(attackEffect.getDuration() / 1000);
        }
        final MapleStatEffect windWalk = player.getStatForBuff(MapleBuffStat.WIND_WALK);
        if (windWalk != null) {
            elementalMaxDamagePerMonster *= windWalk.getDamage() / 100.0;
        }

// D9：同上，魔法側的蓄力技加成公式。
//	if (theSkill.isChargeSkill()) {
//	    elementalMaxDamagePerMonster = (double) (90 * (System.currentTimeMillis() - player.getKeyDownSkill_Time()) / 2000 + 10) * elementalMaxDamagePerMonster * 0.01;
//	}
        if (theSkill != null && theSkill.isChargeSkill() && player.getKeyDownSkill_Time() == 0) {
            return 0;
        }
        final MapleStatEffect homing = player.getStatForBuff(MapleBuffStat.HOMING_BEACON);
        if (homing != null && player.getLinkMid() == monster.getObjectId() && homing.getSourceId() == 5220011) { //bullseye
            elementalMaxDamagePerMonster += (elementalMaxDamagePerMonster * homing.getX() / 100.0);
        }
        final PlayerStats stat = player.getStat();
        elementalMaxDamagePerMonster += (elementalMaxDamagePerMonster * (monster.getStats().isBoss() ? stat.bossdam_r : stat.dam_r)) / 100.0;

        if (elementalMaxDamagePerMonster > DamageCap.get()) {
            if (!defined) {
                elementalMaxDamagePerMonster = DamageCap.get();
            }
        } else if (elementalMaxDamagePerMonster < 0) {
            elementalMaxDamagePerMonster = 1;
        }
        return elementalMaxDamagePerMonster;
    }

    public static final AttackInfo divideAttack(final AttackInfo attack, final int rate) {
        attack.real = false;
        if (rate <= 1) {
            return attack; //lol
        }
        for (AttackPair p : attack.allDamage) {
            if (p.attack != null) {
                for (Pair<Long, Boolean> eachd : p.attack) {
                    eachd.left /= rate; //too ex.
                }
            }
        }
        return attack;
    }

    /** 致命暗襲的機率只對暈眩的怪物有效，其他怪物要扣掉這個部分。 */
    private static int stunCriticalRate(final MapleCharacter chr, final int objectId) {
        if (chr.getJob() != 511 && chr.getJob() != 512) {
            return 0;
        }
        final ISkill skill = SkillFactory.getSkill(5110000);
        final int level = chr.getSkillLevel(skill);
        if (level <= 0) {
            return 0;
        }
        final MapleMonster monster = chr.getMap().getMonsterByOid(objectId);
        return monster != null && monster.isBuffed(MonsterStatus.STUN) ? 0 : skill.getEffect(level).getProb();
    }

    /**
     * 閃．連殺的第 5 下傷害是 2 倍，第 6 下是 4 倍（客戶端 0x79346B）。
     *
     * @param hit 第幾下，從 1 開始
     */
    static int barrageMultiplier(final int skill, final int hit) {
        if (skill != 5121007 && skill != 15111004) {
            return 1;
        }
        return hit == 5 ? 2 : hit == 6 ? 4 : 1;
    }

    /** 瞬‧冰火連擊的效果，沒有學時是 null。 */
    private static MapleStatEffect getFlameMastery(final MapleCharacter player) {
        final ISkill skill = SkillFactory.getSkill(5220001);
        final int level = player.getSkillLevel(skill);
        return level > 0 ? skill.getEffect(level) : null;
    }

    /** 技能的殺傷力 %。瞬‧冰火連擊的殺傷力直接加到兩個噴射技能（客戶端 0x792FDD）。 */
    static int getDamagePercent(final MapleCharacter player, final int skill, final MapleStatEffect effect) {
        if (skill == 5211004 || skill == 5211005) {
            final MapleStatEffect flameMastery = getFlameMastery(player);
            if (flameMastery != null) {
                return effect.getDamage() + flameMastery.getDamage();
            }
        }
        return effect.getDamage();
    }

    private static long burnDamage(final long damage, final MapleStatEffect flameMastery) {
        return burnDamage(damage, flameMastery == null ? 0 : flameMastery.getX());
    }

    /** 火焰噴射每秒的燃燒傷害：這次傷害的 10%，加上瞬‧冰火連擊的 x%。 */
    static long burnDamage(final long damage, final int masteryPercent) {
        return Math.max(1, damage * (10 + masteryPercent) / 100);
    }

    public static final AttackInfo modify_AttackCrit(final AttackInfo attack, final MapleCharacter chr, final int type) {
        final int CriticalRate = chr.getStat().passive_sharpeye_rate();
        final boolean shadow = (type == 2 && chr.getBuffedValue(MapleBuffStat.SHADOWPARTNER) != null) || (type == 1 && chr.getBuffedValue(MapleBuffStat.MIRROR_IMAGE) != null);
        if (attack.skill != 4211006 && attack.skill != 3211003 && attack.skill != 4111004 && (CriticalRate > 0 || attack.skill == 4221001 || attack.skill == 3221007)) { //blizz + shadow meso + m.e no crits
            for (AttackPair p : attack.allDamage) {
                if (p.attack != null) {
                    final int rate = CriticalRate - stunCriticalRate(chr, p.objectid);
                    int hit = 0;
                    final int mid_att = p.attack.size() / 2;
                    final List<Pair<Long, Boolean>> eachd_copy = new ArrayList<>(p.attack);
                    for (Pair<Long, Boolean> eachd : p.attack) {
                        hit++;
                        if (!eachd.right) {
                            if (attack.skill == 4221001) { // 只有最後一擊會致命，機率是技能的 prop
                                final ISkill assassinate = SkillFactory.getSkill(4221001);
                                final int level = chr.getSkillLevel(assassinate);
                                eachd.right = isAssassinateFinalHit(attack) && level > 0 && assassinate.getEffect(level).makeChanceResult();
                            } else if (attack.skill == 3221007 || eachd.left > DamageCap.get()) { //snipe always crit
                                eachd.right = true;
                            } else if (shadow && hit > mid_att) { //shadowpartner copies second half to first half
                                eachd.right = eachd_copy.get(hit - 1 - mid_att).right;
                            } else {
                                //rough calculation
                                eachd.right = (Randomizer.nextInt(100)/*chr.cRand().cRand32__Random_ForMonster() % 100*/) < rate;
                            }
                            eachd_copy.get(hit - 1).right = eachd.right;
                        }
                    }
                }
            }
        }
        return attack;
    }

    public static final AttackInfo parseDmgMa(final LittleEndianAccessor lea) {
        final AttackInfo ret = new AttackInfo();

        lea.skip(1);
        lea.skip(8);
        ret.tbyte = lea.readByte();
        ret.targets = (byte) ((ret.tbyte >>> 4) & 0xF);
        ret.hits = (byte) (ret.tbyte & 0xF);
        lea.skip(8); //?
        ret.skill = lea.readInt();
        lea.skip(12); // ORDER [4] bytes on v.79, [4] bytes on v.80, [1] byte on v.82
        switch (ret.skill) {
            case 2121001: // Big Bang
            case 2221001:
            case 2321001:
            case 22121000: //breath
            case 22151001:
                ret.charge = lea.readInt();
                break;
            default:
                ret.charge = -1;
                break;
        }
        lea.skip(1);
        ret.unk = 0;
        ret.display = lea.readByte(); // Always zero?
        ret.animation = lea.readByte();
        lea.skip(1); // Weapon subclass
        ret.speed = lea.readByte(); // Confirmed
        ret.lastAttackTickCount = lea.readInt(); // Ticks
//        lea.skip(4); //0

        int oid;
        List<Pair<Long, Boolean>> allDamageNumbers;
        ret.allDamage = new ArrayList<>();

        for (int i = 0; i < ret.targets; i++) {
            oid = lea.readInt();
            lea.skip(14); // [1] Always 6?, [3] unk, [4] Pos1, [4] Pos2, [2] seems to change randomly for some attack

            allDamageNumbers = new ArrayList<>();

            for (int j = 0; j < ret.hits; j++) {
                allDamageNumbers.add(new Pair<>(DamageCap.decode(lea.readInt()), false));
            }
            lea.skip(4); // CRC of monster [Wz Editing]
            ret.allDamage.add(new AttackPair(Integer.valueOf(oid), allDamageNumbers));
        }
        ret.position = lea.readPos();

        return ret;
    }

    public static final AttackInfo parseDmgM(final LittleEndianAccessor lea) {
        final AttackInfo ret = new AttackInfo();

        lea.skip(1);
        lea.skip(8);
        ret.tbyte = lea.readByte();
        ret.targets = (byte) ((ret.tbyte >>> 4) & 0xF);
        ret.hits = (byte) (ret.tbyte & 0xF);
        lea.skip(8);
        ret.skill = lea.readInt();
        lea.skip(12); // ORDER [4] bytes on v.79, [4] bytes on v.80, [1] byte on v.82
        switch (ret.skill) {
            case 5101004: // Corkscrew
            case 15101003: // Cygnus corkscrew
            case 5201002: // Gernard
            case 14111006: // Poison bomb
            case 4341002:
            case 4341003:
                ret.charge = lea.readInt();
                break;
            default:
                ret.charge = 0;
                break;
        }
        lea.skip(1);
        ret.unk = 0;
        ret.display = lea.readByte(); // Always zero?
        ret.animation = lea.readByte();
        lea.skip(1); // Weapon class
        ret.speed = lea.readByte(); // Confirmed
        ret.lastAttackTickCount = lea.readInt(); // Ticks
//        lea.skip(4); //0

        ret.allDamage = new ArrayList<>();

        if (ret.skill == 4211006) { // Meso Explosion
            return parseMesoExplosion(lea, ret);
        }
        int oid;
        List<Pair<Long, Boolean>> allDamageNumbers;

        for (int i = 0; i < ret.targets; i++) {
            oid = lea.readInt();
            lea.skip(14); // [1] Always 6?, [3] unk, [4] Pos1, [4] Pos2, [2] seems to change randomly for some attack

            allDamageNumbers = new ArrayList<>();

            for (int j = 0; j < ret.hits; j++) {
                allDamageNumbers.add(new Pair<>(DamageCap.decode(lea.readInt()), false));
            }
            lea.skip(4); // CRC of monster [Wz Editing]
            ret.allDamage.add(new AttackPair(Integer.valueOf(oid), allDamageNumbers));
        }
        ret.position = lea.readPos();
        if (ret.skill == 14111006 && lea.available() >= 4) { // 毒炸彈：玩家的位置後面還有炸彈的位置，毒霧要在那裡
            ret.position = lea.readPos();
        }
        return ret;
    }

    public static final AttackInfo parseDmgR(final LittleEndianAccessor lea) {
        //<-- packet needs revision
        final AttackInfo ret = new AttackInfo();

        lea.skip(1);
        lea.skip(8);
        ret.tbyte = lea.readByte();
        ret.targets = (byte) ((ret.tbyte >>> 4) & 0xF);
        ret.hits = (byte) (ret.tbyte & 0xF);
        lea.skip(8);
        ret.skill = lea.readInt();

        lea.skip(12); // ORDER [4] bytes on v.79, [4] bytes on v.80, [1] byte on v.82

        switch (ret.skill) {
            case 3121004: // Hurricane
            case 3221001: // Pierce
            case 5221004: // Rapidfire
            case 13111002: // Cygnus Hurricane
            case 33121009:
                lea.skip(4); // extra 4 bytes
                break;
        }
        ret.charge = -1;
        lea.skip(1);
        ret.unk = 0;
        ret.display = lea.readByte(); // Always zero?
        ret.animation = lea.readByte();
        lea.skip(1); // Weapon class
        ret.speed = lea.readByte(); // Confirmed
        ret.lastAttackTickCount = lea.readInt(); // Ticks
//        lea.skip(4); //0
        ret.slot = (byte) lea.readShort();
        ret.csstar = (byte) lea.readShort();
        ret.AOE = lea.readByte(); // is AOE or not, TT/ Avenger = 41, Showdown = 0

        int oid;
        List<Pair<Long, Boolean>> allDamageNumbers;
        ret.allDamage = new ArrayList<>();

        for (int i = 0; i < ret.targets; i++) {
            oid = lea.readInt();
            lea.skip(14); // [1] Always 6?, [3] unk, [4] Pos1, [4] Pos2, [2] seems to change randomly for some attack

            allDamageNumbers = new ArrayList<>();
            for (int j = 0; j < ret.hits; j++) {
                allDamageNumbers.add(new Pair<>(DamageCap.decode(lea.readInt()), false));
            }
            lea.skip(4); // CRC of monster [Wz Editing]

            ret.allDamage.add(new AttackPair(Integer.valueOf(oid), allDamageNumbers));
        }
        lea.skip(4);
        ret.position = lea.readPos();

        return ret;
    }

    public static final AttackInfo parseMesoExplosion(final LittleEndianAccessor lea, final AttackInfo ret) {
        byte bullets;
        if (ret.hits == 0) {
            lea.skip(4);
            bullets = lea.readByte();
            for (int j = 0; j < bullets; j++) {
                ret.allDamage.add(new AttackPair(Integer.valueOf(lea.readInt()), null));
                lea.skip(1);
            }
            lea.skip(2); // 8F 02
            return ret;
        }

        int oid;
        List<Pair<Long, Boolean>> allDamageNumbers;

        for (int i = 0; i < ret.targets; i++) {
            oid = lea.readInt();
            lea.skip(12);
            bullets = lea.readByte();
            allDamageNumbers = new ArrayList<>();
            for (int j = 0; j < bullets; j++) {
                allDamageNumbers.add(new Pair<>(DamageCap.decode(lea.readInt()), false)); //m.e. never crits
            }
            ret.allDamage.add(new AttackPair(Integer.valueOf(oid), allDamageNumbers));
            lea.skip(4); // C3 8F 41 94, 51 04 5B 01
        }
        lea.skip(4);
        bullets = lea.readByte();

        for (int j = 0; j < bullets; j++) {
            ret.allDamage.add(new AttackPair(Integer.valueOf(lea.readInt()), null));
            lea.skip(1);
        }
        lea.skip(2); // 8F 02/ 63 02

        return ret;
    }
}
