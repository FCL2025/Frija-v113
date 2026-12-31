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

import constants.JobConstants;

public class SkillEntry {

    // Only UPDATE_SKILLS interprets a negative level as deletion. Login stores it literally.
    static final SkillEntry REMOVED = new SkillEntry((byte) -1, (byte) 0, -1);

    public final byte skillevel;
    public final byte masterlevel;
    public final long expiration;

    public SkillEntry(final byte skillevel, final byte masterlevel, final long expiration) {
        this.skillevel = skillevel;
        this.masterlevel = masterlevel;
        this.expiration = expiration;
    }

    public boolean canKeep(final int id, final int job, final int mapId) {
        return skillevel >= 0 && (!JobConstants.isAranTutorialSkill(id)
                || (skillevel == 1 && job == 2000 && JobConstants.isAranTutorialMap(mapId)));
    }

    SkillEntry forUpdate(final int id, final int job, final int mapId) {
        return canKeep(id, job, mapId) ? this : REMOVED;
    }

    boolean removesSkill() {
        return skillevel < 0 || (skillevel == 0 && masterlevel == 0);
    }

    SkillEntry withEquipment(final byte level) {
        // An absent equipment bonus (0) must not turn the deletion marker into a level-0 skill.
        return level <= 0 || level <= skillevel ? this
                : new SkillEntry(level, (byte) Math.max(level, masterlevel), expiration);
    }
}
