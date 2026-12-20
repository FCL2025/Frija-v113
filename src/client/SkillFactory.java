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
package client;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import provider.MapleData;
import provider.MapleDataProvider;
import provider.MapleDataFileEntry;
import provider.MapleDataProviderFactory;
import provider.MapleDataDirectoryEntry;
import provider.MapleDataTool;
import tools.StringUtil;

public class SkillFactory {

    private static final System.Logger LOG = System.getLogger(SkillFactory.class.getName());

    private record Skills(Map<Integer, ISkill> byId, Map<Integer, List<Integer>> byJob, Map<Integer, SummonSkillEntry> summons) {
    }

    /** Empty until the first {@link #getSkill}. Never changed, only replaced. */
    private static volatile Skills loaded = new Skills(Map.of(), Map.of(), Map.of());

    private static MapleData readNames() {
        return MapleDataProviderFactory.getDataProvider(new File(System.getProperty("net.sf.odinms.wzpath") + "/String.wz")).getData("Skill.img");
    }

    public static final ISkill getSkill(final int id) {
        final Map<Integer, ISkill> skills = loaded.byId();
        if (skills.size() != 0) {
            return skills.get(Integer.valueOf(id));
        }
        return loadSkills(id);
    }

    // Bulk-loads every skill the first time getSkill() is called. Guarded so
    // that concurrent callers block instead of racing to populate the maps
    // together (which corrupted the old plain HashMaps). Preserves the
    // original quirk where the very first (loading) caller gets back null;
    // any caller that arrives while loading is in progress waits for it to
    // finish and gets the real answer instead of triggering a second load.
    private static final synchronized ISkill loadSkills(final int id) {
        if (loaded.byId().size() != 0) {
            return loaded.byId().get(Integer.valueOf(id));
        }
        LOG.log(System.Logger.Level.INFO, "Loading SkillFactory :::");
        loaded = read();
        return null;
    }

    /** Reads every skill again, for {@link server.WzReload}. An error leaves the old ones in use. */
    public static synchronized void reload() {
        loaded = read();
    }

    private static Skills read() {
        final Map<Integer, ISkill> skills = new ConcurrentHashMap<>();
        final Map<Integer, List<Integer>> skillsByJob = new ConcurrentHashMap<>();
        final Map<Integer, SummonSkillEntry> summons = new ConcurrentHashMap<>();
        final MapleData names = readNames();
        final MapleDataProvider datasource = MapleDataProviderFactory.getDataProvider(new File(System.getProperty("net.sf.odinms.wzpath") + "/Skill.wz"));
        final MapleDataDirectoryEntry root = datasource.getRoot();

        int skillid;
        MapleData summon_data;
        SummonSkillEntry sse;

        for (MapleDataFileEntry topDir : root.getFiles()) { // Loop thru jobs
            if (topDir.getName().length() <= 8) {
                for (MapleData data : datasource.getData(topDir.getName())) { // Loop thru each jobs
                    if (data.getName().equals("skill")) {
                        for (MapleData data2 : data) { // Loop thru each jobs
                            if (data2 != null) {
                                skillid = Integer.parseInt(data2.getName());

                                Skill skil = Skill.loadFromData(skillid, data2);
                                List<Integer> job = skillsByJob.get(skillid / 10000);
                                if (job == null) {
                                    job = new ArrayList<>();
                                    skillsByJob.put(skillid / 10000, job);
                                }
                                job.add(skillid);
                                skil.setName(getName(names, skillid));

                                skills.put(skillid, skil);

                                summon_data = data2.getChildByPath("summon/attack1/info");
                                if (summon_data != null) {
                                    sse = new SummonSkillEntry();
                                    sse.attackAfter = (short) MapleDataTool.getInt("attackAfter", summon_data, 999999);
                                    sse.type = (byte) MapleDataTool.getInt("type", summon_data, 0);
                                    sse.mobCount = (byte) MapleDataTool.getInt("mobCount", summon_data, 1);
                                    summons.put(skillid, sse);
                                }
                            }
                        }
                    }
                }
            }
        }
        return new Skills(skills, skillsByJob, summons);
    }

    public static final List<Integer> getSkillsByJob(final int jobId) {
        return loaded.byJob().get(jobId);
    }

    public static final String getSkillName(final int id) {
        ISkill skil = getSkill(id);
        if (skil != null) {
            return skil.getName();
        }
        return null;
    }

    private static String getName(final MapleData names, final int id) {
        String strId = Integer.toString(id);
        strId = StringUtil.getLeftPaddedStr(strId, '0', 7);
        MapleData skillroot = names.getChildByPath(strId);
        if (skillroot != null) {
            return MapleDataTool.getString(skillroot.getChildByPath("name"), "");
        }
        return null;
    }

    public static final SummonSkillEntry getSummonData(final int skillid) {
        return loaded.summons().get(skillid);
    }

    public static final Collection<ISkill> getAllSkills() {
        return loaded.byId().values();
    }
}
