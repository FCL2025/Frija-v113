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

import constants.JobConstants;
import java.util.ArrayList;
import java.util.List;

import client.ISkill;
import client.MapleClient;
import client.MapleCharacter;
import client.MapleStat;
import client.PlayerStats;
import client.SkillFactory;
import server.Randomizer;
import tools.FileoutputUtil;
import tools.Pair;
import tools.data.input.SeekableLittleEndianAccessor;
import tools.packet.CharacterPacket;

public class StatsHandling {

    private static final System.Logger LOG = System.getLogger(StatsHandling.class.getName());

    public static final void distributeAP(final SeekableLittleEndianAccessor slea, final MapleClient c, final MapleCharacter chr) {
        final List<Pair<MapleStat, Integer>> statupdate = new ArrayList<>(2);
        c.send(CharacterPacket.updatePlayerStats(statupdate, true, chr.getJob()));
        chr.updateTick(slea.readInt());

        final PlayerStats stat = chr.getStat();
        final int job = chr.getJob();
        if (chr.getRemainingAp() > 0) {
            switch (slea.readInt()) {
                case 64: // Str
                    if (stat.getStr() >= PlayerStats.MAX_STAT) {
                        return;
                    }
                    stat.setStr((short) (stat.getStr() + 1));
                    statupdate.add(new Pair<>(MapleStat.STR, (int) stat.getStr()));
                    break;
                case 128: // Dex
                    if (stat.getDex() >= PlayerStats.MAX_STAT) {
                        return;
                    }
                    stat.setDex((short) (stat.getDex() + 1));
                    statupdate.add(new Pair<>(MapleStat.DEX, (int) stat.getDex()));
                    break;
                case 256: // Int
                    if (stat.getInt() >= PlayerStats.MAX_STAT) {
                        return;
                    }
                    stat.setInt((short) (stat.getInt() + 1));
                    statupdate.add(new Pair<>(MapleStat.INT, (int) stat.getInt()));
                    break;
                case 512: // Luk
                    if (stat.getLuk() >= PlayerStats.MAX_STAT) {
                        return;
                    }
                    stat.setLuk((short) (stat.getLuk() + 1));
                    statupdate.add(new Pair<>(MapleStat.LUK, (int) stat.getLuk()));
                    break;
                case 2048: // HP
                    int maxhp = stat.getMaxHp();
                    if (chr.getHpApUsed() >= 10000 || maxhp >= PlayerStats.MAX_HP) {
                        return;
                    }
                    if (job == 0) { // Beginner
                        maxhp += Randomizer.rand(8, 12);
                    } else if ((job >= 100 && job <= 132) || (job >= 3200 && job <= 3212)) { // Warrior
                        ISkill improvingMaxHP = SkillFactory.getSkill(1000001);
                        int improvingMaxHPLevel = c.getPlayer().getSkillLevel(improvingMaxHP);
                        maxhp += Randomizer.rand(20, 25);
                        if (improvingMaxHPLevel >= 1) {
                            maxhp += improvingMaxHP.getEffect(improvingMaxHPLevel).getY();
                        }
                    } else if ((job >= 200 && job <= 232) || (JobConstants.isEvan(job))) { // Magician
                        maxhp += Randomizer.rand(10, 20);
                    } else if ((job >= 300 && job <= 322) || (job >= 400 && job <= 434) || (job >= 1300 && job <= 1312) || (job >= 1400 && job <= 1412) || (job >= 3300 && job <= 3312)) { // Bowman
                        maxhp += Randomizer.rand(16, 20);
                    } else if ((job >= 500 && job <= 522) || (job >= 3500 && job <= 3512)) { // Pirate
                        ISkill improvingMaxHP = SkillFactory.getSkill(5100000);
                        int improvingMaxHPLevel = c.getPlayer().getSkillLevel(improvingMaxHP);
                        maxhp += Randomizer.rand(18, 22);
                        if (improvingMaxHPLevel >= 1) {
                            maxhp += improvingMaxHP.getEffect(improvingMaxHPLevel).getY();
                        }
                    } else if (job >= 1500 && job <= 1512) { // Pirate
                        ISkill improvingMaxHP = SkillFactory.getSkill(15100000);
                        int improvingMaxHPLevel = c.getPlayer().getSkillLevel(improvingMaxHP);
                        maxhp += Randomizer.rand(18, 22);
                        if (improvingMaxHPLevel >= 1) {
                            maxhp += improvingMaxHP.getEffect(improvingMaxHPLevel).getY();
                        }
                    } else if (job >= 1100 && job <= 1112) { // Soul Master
                        ISkill improvingMaxHP = SkillFactory.getSkill(11000000);
                        int improvingMaxHPLevel = c.getPlayer().getSkillLevel(improvingMaxHP);
                        maxhp += Randomizer.rand(36, 42);
                        if (improvingMaxHPLevel >= 1) {
                            maxhp += improvingMaxHP.getEffect(improvingMaxHPLevel).getY();
                        }
                    } else if (job >= 1200 && job <= 1212) { // Flame Wizard
                        maxhp += Randomizer.rand(15, 21);
                    } else if (job >= 2000 && job <= 2112) { // Aran
                        maxhp += Randomizer.rand(40, 50);
                    } else { // GameMaster
                        maxhp += Randomizer.rand(50, 100);
                    }
                    maxhp = Math.min(PlayerStats.MAX_HP, Math.abs(maxhp));
                    chr.setHpApUsed((short) (chr.getHpApUsed() + 1));
                    stat.setMaxHp(maxhp);
                    statupdate.add(new Pair<>(MapleStat.MAXHP, maxhp));
                    break;
                case 8192: // MP
                    int maxmp = stat.getMaxMp();
                    if (chr.getHpApUsed() >= 10000 || maxmp >= PlayerStats.MAX_MP) {
                        return;
                    }
                    if (job == 0) { // Beginner
                        maxmp += Randomizer.rand(6, 8);
                    } else if (job >= 100 && job <= 132) { // Warrior
                        maxmp += Randomizer.rand(2, 4);
                    } else if ((job >= 200 && job <= 232) || (JobConstants.isEvan(job)) || (job >= 3200 && job <= 3212)) { // Magician
                        ISkill improvingMaxMP = SkillFactory.getSkill(2000001);
                        int improvingMaxMPLevel = c.getPlayer().getSkillLevel(improvingMaxMP);
                        maxmp += Randomizer.rand(18, 20);
                        if (improvingMaxMPLevel >= 1) {
                            maxmp += improvingMaxMP.getEffect(improvingMaxMPLevel).getY();
                        }
                    } else if ((job >= 300 && job <= 322) || (job >= 400 && job <= 434) || (job >= 500 && job <= 522) || (job >= 3200 && job <= 3212) || (job >= 3500 && job <= 3512) || (job >= 1300 && job <= 1312) || (job >= 1400 && job <= 1412) || (job >= 1500 && job <= 1512)) { // Bowman
                        maxmp += Randomizer.rand(10, 12);
                    } else if (job >= 1100 && job <= 1112) { // Soul Master
                        maxmp += Randomizer.rand(6, 9);
                    } else if (job >= 1200 && job <= 1212) { // Flame Wizard
                        ISkill improvingMaxMP = SkillFactory.getSkill(12000000);
                        int improvingMaxMPLevel = c.getPlayer().getSkillLevel(improvingMaxMP);
                        maxmp += Randomizer.rand(18, 20);
                        if (improvingMaxMPLevel >= 1) {
                            maxmp += improvingMaxMP.getEffect(improvingMaxMPLevel).getY();
                        }
                    } else if (job >= 2000 && job <= 2112) { // Aran
                        maxmp += Randomizer.rand(6, 9);
                    } else { // GameMaster
                        maxmp += Randomizer.rand(50, 100);
                    }
                    maxmp += ((stat.getTotalInt()/15) + (stat.getTotalInt()/120));
                    maxmp = Math.min(PlayerStats.MAX_MP, Math.abs(maxmp));
                    chr.setHpApUsed((short) (chr.getHpApUsed() + 1));
                    stat.setMaxMp(maxmp);
                    statupdate.add(new Pair<>(MapleStat.MAXMP, maxmp));
                    break;
                default:
                    c.send(CharacterPacket.updatePlayerStats(CharacterPacket.EMPTY_STATUPDATE, true, chr.getJob()));
                    return;
            }
            chr.setRemainingAp((short) (chr.getRemainingAp() - 1));
            statupdate.add(new Pair<>(MapleStat.AVAILABLEAP, (int) chr.getRemainingAp()));
            c.send(CharacterPacket.updatePlayerStats(statupdate, true, chr.getJob()));
        }
    }

    public static final void distributeSP(final int skillid, final MapleClient c, final MapleCharacter chr) {
        boolean isBeginnerSkill = false;
        final int remainingSp;

        switch (skillid) {
            case 1000:
            case 1001:
            case 1002: {
                final int snailsLevel = chr.getLearnedSkillLevel(SkillFactory.getSkill(1000));
                final int recoveryLevel = chr.getLearnedSkillLevel(SkillFactory.getSkill(1001));
                final int nimbleFeetLevel = chr.getLearnedSkillLevel(SkillFactory.getSkill(1002));
                remainingSp = Math.min((chr.getLevel() - 1), 6) - snailsLevel - recoveryLevel - nimbleFeetLevel;
                isBeginnerSkill = true;
                break;
            }
            case 10001000:
            case 10001001:
            case 10001002: {
                final int snailsLevel = chr.getLearnedSkillLevel(SkillFactory.getSkill(10001000));
                final int recoveryLevel = chr.getLearnedSkillLevel(SkillFactory.getSkill(10001001));
                final int nimbleFeetLevel = chr.getLearnedSkillLevel(SkillFactory.getSkill(10001002));
                remainingSp = Math.min((chr.getLevel() - 1), 6) - snailsLevel - recoveryLevel - nimbleFeetLevel;
                isBeginnerSkill = true;
                break;
            }
            case 20001000:
            case 20001001:
            case 20001002: {
                final int snailsLevel = chr.getLearnedSkillLevel(SkillFactory.getSkill(20001000));
                final int recoveryLevel = chr.getLearnedSkillLevel(SkillFactory.getSkill(20001001));
                final int nimbleFeetLevel = chr.getLearnedSkillLevel(SkillFactory.getSkill(20001002));
                remainingSp = Math.min((chr.getLevel() - 1), 6) - snailsLevel - recoveryLevel - nimbleFeetLevel;
                isBeginnerSkill = true;
                break;
            }
            case 20011000:
            case 20011001:
            case 20011002: {
                final int snailsLevel = chr.getLearnedSkillLevel(SkillFactory.getSkill(20011000));
                final int recoveryLevel = chr.getLearnedSkillLevel(SkillFactory.getSkill(20011001));
                final int nimbleFeetLevel = chr.getLearnedSkillLevel(SkillFactory.getSkill(20011002));
                remainingSp = Math.min((chr.getLevel() - 1), 6) - snailsLevel - recoveryLevel - nimbleFeetLevel;
                isBeginnerSkill = true;
                break;
            }
            case 30001000:
            case 30001001:
            case 30000002: {
                final int snailsLevel = chr.getLearnedSkillLevel(SkillFactory.getSkill(30001000));
                final int recoveryLevel = chr.getLearnedSkillLevel(SkillFactory.getSkill(30001001));
                final int nimbleFeetLevel = chr.getLearnedSkillLevel(SkillFactory.getSkill(30000002));
                remainingSp = Math.min((chr.getLevel() - 1), 9) - snailsLevel - recoveryLevel - nimbleFeetLevel;
                isBeginnerSkill = true; //resist can max ALL THREE
                break;
            }
            default: {
                remainingSp = chr.getRemainingSp(JobConstants.getSkillBookForSkill(skillid));
                break;
            }
        }
        final ISkill skill = SkillFactory.getSkill(skillid);

        if (skill.hasRequiredSkill()) {
            if (chr.getLearnedSkillLevel(SkillFactory.getSkill(skill.getRequiredSkillId())) < skill.getRequiredSkillLevel()) {
                // 刻意保留：記錄「加點到前置技能不足的技能」這個自動封鎖檢查存在，
                // 但被關掉了，現在只是安靜地 return。
//                AutobanManager.getInstance().addPoints(c, 1000, 0, "Trying to learn a skill without the required skill (" + skillid + ")");
                // The client also counts a required skill that the equipment gives, and waits for an answer
                c.send(CharacterPacket.enableActions());
                return;
            }
        }
        final int maxlevel = skill.isFourthJob() ? chr.getMasterLevel(skill) : skill.getMaxLevel();
        final int curLevel = chr.getLearnedSkillLevel(skill);

        if (skill.isInvisible() && chr.getLearnedSkillLevel(skill) == 0) {
            if ((skill.isFourthJob() && chr.getMasterLevel(skill) == 0) || (!skill.isFourthJob() && maxlevel < 10 && !isBeginnerSkill)) {
                // 刻意保留：記錄「加點到隱藏技能」這個自動封鎖檢查存在，但被關掉了，
                // 現在只是安靜地 return。
                //AutobanManager.getInstance().addPoints(c, 1000, 0, "Illegal distribution of SP to invisible skills (" + skillid + ")");
                return;
            }
        }

        for (int i : JobConstants.blockedSkills) {
            if (skill.getId() == i) {
                chr.dropMessage(1, "You may not add this skill.");
                return;
            }
        }
        if ((remainingSp > 0 && curLevel + 1 <= maxlevel) && skill.canBeLearnedBy(chr.getJob())) {
            if (!isBeginnerSkill) {
                final int skillbook = JobConstants.getSkillBookForSkill(skillid);
                chr.setRemainingSp(chr.getRemainingSp(skillbook) - 1, skillbook);
            }
            c.send(CharacterPacket.updateSp(chr, false));
            chr.changeSkillLevel(skill, (byte) (curLevel + 1), chr.getMasterLevel(skill));
        } else if (!skill.canBeLearnedBy(chr.getJob())) {
            // 刻意保留：記錄「加點到別的職業的技能」這個自動封鎖檢查存在，但被關掉了，
            // 現在只是安靜地 return。
//            AutobanManager.getInstance().addPoints(c, 1000, 0, "Trying to learn a skill for a different job (" + skillid + ")");
            return;
        }
    }

    public static final void autoAssignAP(final SeekableLittleEndianAccessor slea, final MapleClient c, final MapleCharacter chr) {
        chr.updateTick(slea.readInt());
        slea.skip(4);
        if (slea.available() < 16) {
            LOG.log(System.Logger.Level.INFO, "AutoAssignAP : \n" + slea.toString(true));
            FileoutputUtil.log(FileoutputUtil.PacketEx_Log, "AutoAssignAP : \n" + slea.toString(true));
            return;
        }
        final int PrimaryStat = slea.readInt();
        final int amount = slea.readInt();
        final int SecondaryStat = slea.readInt();
        final int amount2 = slea.readInt();
        if (amount < 0 || amount2 < 0) {
            return;
        }

        final PlayerStats playerst = chr.getStat();

        List<Pair<MapleStat, Integer>> statupdate = new ArrayList<>(2);
        c.send(CharacterPacket.updatePlayerStats(statupdate, true, chr.getJob()));

        final MapleStat primary = autoApStat(PrimaryStat);
        final MapleStat secondary = autoApStat(SecondaryStat);
        if (primary == null || secondary == null || primary == secondary
                || chr.getRemainingAp() != (long) amount + amount2) {
            return;
        }
        final int used = addAutoAp(playerst, primary, amount, statupdate)
                + addAutoAp(playerst, secondary, amount2, statupdate);
        chr.setRemainingAp((short) (chr.getRemainingAp() - used));
        statupdate.add(new Pair<>(MapleStat.AVAILABLEAP, (int) chr.getRemainingAp()));
        c.send(CharacterPacket.updatePlayerStats(statupdate, true, chr.getJob()));
    }

    /** 自動配點封包裡的能力值代碼，不是力敏智幸時回傳 null。 */
    private static MapleStat autoApStat(final int code) {
        return switch (code) {
            case 64 -> MapleStat.STR;
            case 128 -> MapleStat.DEX;
            case 256 -> MapleStat.INT;
            case 512 -> MapleStat.LUK;
            default -> null;
        };
    }

    /**
     * 有多少點就加多少點，超過 {@link PlayerStats#MAX_STAT} 的部分留在剩餘點數裡。
     *
     * @return 實際加上的點數
     */
    private static int addAutoAp(final PlayerStats stats, final MapleStat stat, final int amount,
            final List<Pair<MapleStat, Integer>> statupdate) {
        final int current = switch (stat) {
            case STR -> stats.getStr();
            case DEX -> stats.getDex();
            case INT -> stats.getInt();
            default -> stats.getLuk();
        };
        final int added = Math.min(amount, PlayerStats.MAX_STAT - current);
        final short value = (short) (current + added);
        switch (stat) {
            case STR -> stats.setStr(value);
            case DEX -> stats.setDex(value);
            case INT -> stats.setInt(value);
            default -> stats.setLuk(value);
        }
        statupdate.add(new Pair<>(stat, (int) value));
        return added;
    }
}
