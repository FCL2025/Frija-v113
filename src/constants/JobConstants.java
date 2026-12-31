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
package constants;

/**
 * 職業與技能相關的常數與 id 範圍判斷。
 *
 * <p>從 {@code GameConstants} 拆出來的一半：凡是拿 jobId 或 skillId 去分類的
 * 都收在這裡。包含五大職業族群的判斷（{@link #isAdventurer}、{@link #isKOC}、
 * {@link #isAran}、{@link #isEvan}、{@link #isResist}）、轉職階級換算
 * （{@link #getJobNumber}）、技能書與精通技能
 * （{@link #getSkillBook}、{@link #getMasterySkill}），以及攻擊／召喚獸的
 * 攻擊延遲表（{@link #getAttackDelay}、{@link #getSummonAttackDelay}）。
 *
 * <p>與物品有關的判斷在 {@code ItemConstants}，與地圖有關的在
 * {@code MapConstants}。
 */
public class JobConstants {

    public static final int[] blockedSkills = {4341003};

    public static boolean isJobFamily(final int baseJob, final int currentJob) {
        return currentJob >= baseJob && currentJob / 100 == baseJob / 100;
    }

    public static boolean isKOC(final int job) {
        return job >= 1000 && job < 2000;
    }

    public static boolean isEvan(final int job) {
        return job == 2001 || (job >= 2200 && job <= 2218);
    }

    public static boolean isAran(final int job) {
        return job >= 2000 && job <= 2112 && job != 2001;
    }

    public static boolean isResist(final int job) {
        return job >= 3000 && job <= 3512;
    }

    public static boolean isAdventurer(final int job) {
        return job >= 0 && job < 1000;
    }

    public static boolean isRecoveryIncSkill(final int id) {
        switch (id) {
            case 1110000:
            case 2000000:
            case 1210000:
            case 11110000:
            case 4100002:
            case 4200001:
                return true;
        }
        return false;
    }

    /** 武神防禦（狂狼勇士是防禦戰術）：受到的傷害乘以 x / 1000。沒有這種技能的職業回傳 0。 */
    public static int getAchillesSkill(final int job) {
        return switch (job) {
            case 112 -> 1120004;
            case 122 -> 1220005;
            case 132 -> 1320005;
            case 2112 -> 21120004;
            default -> 0;
        };
    }

    /** 魔力激發（2110001、2210001、12110001）會增加傷害與消耗 MP 的技能，與客戶端的清單相同（0x76F461）。 */
    public static boolean isAmplifiedMagic(final int skillId) {
        return switch (skillId) {
            case 2001004, 2001005,
                 2101004, 2101005, 2111002, 2111003, 2111006, 2121001, 2121003, 2121006, 2121007,
                 2201004, 2201005, 2211002, 2211003, 2211006, 2221001, 2221003, 2221006, 2221007,
                 12001003, 12101002, 12101006, 12111003, 12111005, 12111006 -> true;
            default -> false;
        };
    }

    /** 究極神盾：擋下近身攻擊時讓怪物昏迷。沒有這個技能的職業回傳 0。 */
    public static int getShieldGuardSkill(final int job) {
        return switch (job) {
            case 112 -> 1120005;
            case 122 -> 1220006;
            default -> 0;
        };
    }

    public static boolean isLinkedAranSkill(final int id) {
        return getLinkedAranSkill(id) != id;
    }

    public static int getLinkedAranSkill(final int id) {
        switch (id) {
            case 21110007:
            case 21110008:
                return 21110002;
            case 21120009:
            case 21120010:
                return 21120002;
            case 4321001:
                return 4321000;
            case 33101006:
            case 33101007:
                return 33101005;
            case 33101008:
                return 33101004;
            case 35101009:
            case 35101010:
                return 35100008;
            case 35111009:
            case 35111010:
                return 35111001;
        }
        return id;
    }

    public static int getBOF_ForJob(final int job) {
        if (isAdventurer(job)) {
            return 12;
        } else if (isKOC(job)) {
            return 10000012;
        } else if (isResist(job)) {
            return 30000012;
        } else if (isEvan(job)) {
            return 20010012;
        }
        return 20000012;
    }

    public static boolean isElementAmp_Skill(final int skill) {
        switch (skill) {
            case 2110001:
            case 2210001:
            case 12110001:
            case 22150000:
                return true;
        }
        return false;
    }

    public static int getMPEaterForJob(final int job) {
        switch (job) {
            case 210:
            case 211:
            case 212:
                return 2100000;
            case 220:
            case 221:
            case 222:
                return 2200000;
            case 230:
            case 231:
            case 232:
                return 2300000;
        }
        return 2100000; // Default, in case GM
    }

    public static boolean isPyramidSkill(final int skill) {
        switch (skill) {
            case 1020:
            case 10001020:
            case 20001020:
            case 20011020:
            case 30001020:
                return true;
        }
        return false;
    }

    public static boolean isMulungSkill(final int skill) {
        switch (skill) {
            case 1009:
            case 1010:
            case 1011:
            case 10001009:
            case 10001010:
            case 10001011:
            case 20001009:
            case 20001010:
            case 20001011:
            case 20011009:
            case 20011010:
            case 20011011:
            case 30001009:
            case 30001010:
            case 30001011:
                return true;
        }
        return false;
    }

    /**
     * 職業所屬族群的初心者職業 id，初心者技能（0 轉）都掛在它底下。
     */
    public static int getBeginnerJob(final int job) {
        if (isKOC(job)) {
            return 1000;
        } else if (isEvan(job)) {
            return 2001;
        } else if (isAran(job)) {
            return 2000;
        } else if (isResist(job)) {
            return 3000;
        }
        return 0;
    }

    /**
     * 技能是否屬於這個職業一路轉職上來的職業線（不含初心者技能）。
     *
     * <p>和 {@code Skill.canBeLearnedBy} 不同：那一個只比較各位數的大小，
     * 箭神（322）會被當成能學獵人（310）的技能。這裡要求二轉的分支相同。
     */
    public static boolean isJobLineSkill(final int job, final int skill) {
        final int skillJob = skill / 10000;
        if (skillJob == getBeginnerJob(skillJob) || skillJob / 100 != job / 100) {
            return false;
        }
        return skillJob % 100 == 0 || (skillJob / 10 == job / 10 && skillJob % 10 <= job % 10);
    }

    /**
     * 只在特定地圖或活動中暫時使用的初心者技能，一般角色不該學會。
     *
     * <p>武陵道場的技能尤其不能學：{@code PlayerHandler} 只在角色「沒有」這個技能時
     * 才檢查地圖並扣除能量。有期限的騎乘技能另由 {@code ISkill.isTimeLimited} 判斷。
     */
    public static boolean isEventSkill(final int skill) {
        if (isMulungSkill(skill) || isPyramidSkill(skill) || isAranTutorialSkill(skill)) {
            return true;
        }
        switch (skill) {
            case 1016: // 低等級怪物騎乘
            case 10001017:
            case 20001041:
            case 9000: // 肥肥、木妖、綠水靈的弱點攻擊
            case 9001:
            case 9002:
            case 10009000:
            case 10009001:
            case 10009002:
            case 20009000:
            case 20009001:
            case 20009002:
            case 10001013: // String.wz 裡沒有名稱
            case 20001013: // 助手
                return true;
        }
        return false;
    }

    public static boolean isAranTutorialSkill(final int id) {
        return id >= 20000014 && id <= 20000018;
    }

    /** The opening battle, including the portals that give each combo before the warp. */
    public static boolean isAranTutorialMap(final int mapId) {
        return mapId / 1000 == 914000;
    }

    /** 召喚獸兩次攻擊的平均間隔下限。客戶端是 3000 毫秒，砲台章魚王與海鷗突擊隊是 1500（0x76EC3C）。 */
    public static int getSummonAttackInterval(final int id) {
        return id == 5220002 || id == 5211002 ? 1400 : 2000;
    }

    public static short getSummonAttackDelay(final int id) {
        switch (id) {
            case 15001004: // Lightning
            case 14001005: // Darkness
            case 13001004: // Storm
            case 12001004: // Flame
            case 11001004: // Soul
            case 3221005: // Freezer
            case 3211005: // Golden Eagle
            case 3121006: // Phoenix
            case 3111005: // Silver Hawk
            case 2321003: // Bahamut
            case 2311006: // Summon Dragon
            case 2221005: // Infrit
            case 2121005: // Elquines
                return 3030;
            case 5211001: // Octopus
            case 5211002: // Gaviota
            case 5220002: // Support Octopus
                return 1400; // 客戶端最快 1500（0x76EC3C）
            case 3211002: // Puppet
            case 3111002: // Puppet
            case 1321007: // Beholder
            case 4341006:
            case 35121009:
            case 35121010:
            case 35111011:
            case 35111002:
                return 0;
        }
        return 0;
    }

    public static short getAttackDelay(final int id) {
        switch (id) { // Assume it's faster(2)
            case 4321001: //tornado spin
                return 40; //reason being you can spam with final assaulter
            case 3121004: // Storm of Arrow
            case 33121009:
            case 13111002: // Storm of Arrow
            case 5221004: // Rapidfire
            case 4221001: //Assassinate?
            case 5201006: // Recoil shot/ Back stab shot
                return 120;
            case 13101005: // Storm Break
                return 360;
            case 5001003: // Double Fire
            case 2301002: // Heal
                return 390;
            case 5001001: // Straight/ Flash Fist
            case 15001001: // Straight/ Flash Fist
            case 1321003: // Rush
            case 1221007: // Rush
            case 1121006: // Rush
                return 450;
            case 5211004: // Flamethrower
            case 5211005: // Ice Splitter
            case 4201005: // Savage blow
                return 480;
            case 0: // Normal Attack, TODO delay for each weapon type
            case 5111002: // Energy Blast
            case 15101005: // Energy Blast
            case 1001004: // Power Strike
            case 11001002: // Power Strike
            case 1001005: // Slash Blast
            case 11001003: // Slash Blast
            case 1311005: // Sacrifice
                return 570;
            //case 2101004: // Fire Arrow
            case 12101002: // Fire Arrow
            case 2101005: // Poison Breath
            case 2121003: // Fire Demon
            case 2221003: // Ice Demon
            case 2121006: // Paralyze
            case 3111006: // Strafe
            case 311004: // Arrow Rain
            case 13111000: // Arrow Rain
            case 3111003: // Inferno
            case 3101005: // Arrow Bomb
            case 4001344: // Lucky Seven
            case 14001004: // Lucky seven
            case 4121007: // Triple Throw
            case 14111005: // Triple Throw
            case 4111004: // Shadow Meso
            case 4101005: // Drain
            case 4211004: // Band of Thieves
            case 4201004: // Steal
            case 4001334: // Double Stab
            case 5221007: // Battleship Cannon
            case 1211002: // Charged blow
            case 1311003: // Dragon Fury : Spear
            case 1311004: // Dragon Fury : Pole Arm
            case 3211006: // Strafe
            case 3211004: // Arrow Eruption
            case 3211003: // Blizzard Arrow
            case 3201005: // Iron Arrow
            case 3221001: // Piercing
            case 4111005: // Avenger
            case 14111002: // Avenger
            case 5201001: // Invisible shot
            case 5101004: // Corkscrew Blow
            case 15101003: // Corkscrew Blow
            case 1121008: // Brandish
            case 11111004: // Brandish
            case 1221009: // Blast
                return 600;
            case 5201004: // Blank Shot/ Fake shot
            case 5211000: // Burst Fire/ Triple Fire
            case 5001002: // Sommersault Kick
            case 15001002: // Sommersault Kick
            case 4221007: // Boomerang Stab
            case 1311001: // Spear Crusher, 16~30 pts = 810
            case 1311002: // PA Crusher, 16~30 pts = 810
            case 2221006: // Chain Lightning
                return 660;
            case 4121008: // Ninja Storm
            case 5211006: // Homing Beacon
            case 5221008: // Battleship Torpedo
            case 5101002: // Backspin Blow
            case 2001005: // Magic Claw
            case 12001003: // Magic Claw
            case 2001004: // Energy Bolt
            case 2301005: // Holy Arrow
            case 2121001: // Big Bang
            case 2221001: // Big Bang
            case 2321001: // Big Bang
            case 2321007: // Angel's Ray
            case 2201005: // Thunderbolt
            case 2201004: // Cold Beam
            case 2211002: // Ice Strike
            case 4211006: // Meso Explosion
            case 5121005: // Snatch
            case 12111006: // Fire Strike
            case 11101004: // Soul Blade
                return 750;
            case 15111007: // Shark Wave
            case 2111006: // Elemental Composition
            case 2211006: // Elemental Composition
                return 810;
            case 13111006: // Wind Piercing
            case 4211002: // Assaulter
            case 5101003: // Double Uppercut
            case 2111002: // Explosion
                return 900;
            case 5121003: // Energy Orb
            case 2311004: // Shining Ray
                return 930;
            case 13111007: // Wind Shot
                return 960;
            case 14101006: // Vampire
            case 4121003: // Showdown
            case 4221003: // Showdown
                return 1020;
            case 12101006: // Fire Pillar
                return 1050;
            case 5121001: // Dragon Strike
                return 1060;
            case 2211003: // Thunder Spear
            case 1311006: // Dragon Roar
                return 1140;
            case 11111006: // Soul Driver
                return 1230;
            case 12111005: // Flame Gear
                return 1260;
            case 2111003: // Poison Mist
                return 1320;
            case 5111006: // Shockwave
            case 15111003: // Shockwave
                return 1500;
            case 5121007: // Barrage
            case 15111004: // Barrage
                return 1830;
            case 5221003: // Ariel Strike
            case 5121004: // Demolition
                return 2160;
            case 2321008: // Genesis
                return 2700;
            case 2121007: // Meteor Shower
            case 10001011: // Meteo Shower
            case 2221007: // Blizzard
                return 3060;
        }
        // TODO delay for final attack, weapon type, swing,stab etc
        return 330; // Default usually
    }

    public static int getSkillBook(final int job) {
        if (job >= 2210 && job <= 2218) {
            return job - 2209;
        }
        switch (job) {
            case 3210:
            case 3310:
            case 3510:
                return 1;
            case 3211:
            case 3311:
            case 3511:
                return 2;
            case 3212:
            case 3312:
            case 3512:
                return 3;
        }
        return 0;
    }

    public static int getSkillBookForSkill(final int skillid) {
        return getSkillBook(skillid / 10000);
    }

    public static boolean isApplicableSkill(int skil) {
        return skil < 40000000 && (skil % 10000 < 8000 || skil % 10000 > 8003); //no additional/decent skills
    }

    public static boolean isApplicableSkill_(int skil) { //not applicable to saving but is more of temporary
        return skil >= 90000000 || (skil % 10000 >= 8000 && skil % 10000 <= 8003);
    }

    public static int getMasterySkill(final int job) {
        if (job >= 1410 && job <= 1412) {
            return 14100000;
        } else if (job >= 410 && job <= 412) {
            return 4100000;
        } else if (job >= 520 && job <= 522) {
            return 5200000;
        }
        return 0;
    }

    public static int getExpRate_Below10(final int job) {
        if (JobConstants.isEvan(job)) {
            return 1;
        } else if (JobConstants.isAran(job) || JobConstants.isKOC(job)) {
            return 5;
        }
        return 1;
    }

    public static int getJobNumber(int jobz) {
        int job = (jobz % 1000);
        if (job / 100 == 0) {
            return 0; //beginner
        } else if (job / 10 == 0) {
            return 1;
        } else {
            return 2 + (job % 10);
        }
    }
}
