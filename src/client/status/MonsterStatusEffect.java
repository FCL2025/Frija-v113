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
package client.status;

import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import server.life.MobSkill;

public class MonsterStatusEffect {

    private MonsterStatus stati;
    private final int skill;
    private final MobSkill mobskill;
    private final boolean monsterSkill;
    private Integer x;
    private int casterId; // 0 = not caused by a player
    private ScheduledFuture<?> cancelTask;
    private ScheduledFuture<?> poisonSchedule;
    private ScheduledFuture<?> poisonStatusSchedule;

    public MonsterStatusEffect(final MonsterStatus stat, final Integer x, final int skillId, final MobSkill mobskill, final boolean monsterSkill) {
        this.stati = stat;
        this.skill = skillId;
        this.monsterSkill = monsterSkill;
        this.mobskill = mobskill;
        this.x = x;
    }

    public final MonsterStatus getStati() {
        return stati;
    }

    public final Integer getX() {
        return x;
    }

    public final void setValue(final MonsterStatus status, final Integer newVal) {
        stati = status;
        x = newVal;
    }

    public final int getSkill() {
        return skill;
    }

    /**
     * Character id of the player who caused this effect, 0 if there is none.
     */
    public final int getCasterId() {
        return casterId;
    }

    public final void setCasterId(final int casterId) {
        this.casterId = casterId;
    }

    public final MobSkill getMobSkill() {
        return mobskill;
    }

    public final boolean isMonsterSkill() {
        return monsterSkill;
    }

    public final void setCancelTask(final ScheduledFuture<?> cancelTask) {
        this.cancelTask = cancelTask;
    }

    public final void setPoisonSchedule(final ScheduledFuture<?> poisonSchedule) {
        this.poisonSchedule = poisonSchedule;
    }
    
    public final void setPoisonStatusSchedule(final ScheduledFuture<?> poisonStatusSchedule) {
        this.poisonStatusSchedule = poisonStatusSchedule;
    }

    /**
     * Milliseconds until the running damage over time hits again, 1000 if there is none.
     * Never close to 0: the effect that takes over has to be registered before its first hit.
     */
    public final long getNextPoisonTick() {
        final ScheduledFuture<?> running = this.poisonSchedule;
        return running == null ? 1000 : Math.clamp(running.getDelay(TimeUnit.MILLISECONDS), 100, 1000);
    }

    public final void cancelTask() {
        if (this.cancelTask != null) {
            this.cancelTask.cancel(false);
        }
        this.cancelTask = null;
    }

    public final void cancelPoisonSchedule() {
        if (this.poisonSchedule != null) {
            try {
                this.poisonSchedule.cancel(false);
            } catch (NullPointerException e) {
                // cancel() failing does not matter - the field is nulled out regardless.
            } //set to null anyway.
        }
        this.poisonSchedule = null;
        
        if (this.poisonStatusSchedule != null) {
        try {
                this.poisonStatusSchedule.cancel(false);
        } catch(NullPointerException e) {
            // cancel() failing does not matter - the field is nulled out regardless.
        } //set to null anyway.
        }
        this.poisonStatusSchedule = null;
    }
}
