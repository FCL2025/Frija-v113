/*
 * 史丹的第二次傳授（強化合成）
 * 結束 NPC：史丹（2110004）
 *
 * 帶著 4260003 回來，強化合成就升到 2 級。伺服器在接下任務時也會呼叫 end，這時任務還沒開始。
 */
var ITEM = 4260003;
var LEVEL = 2;
var status = -1;

function start(mode, type, selection) {
    qm.dispose();
}

function end(mode, type, selection) {
    if (qm.getQuestStatus(6033) != 1) {
        qm.forceStartQuest();
        qm.dispose();
        return;
    }
    if (!qm.haveItem(ITEM, 1)) {
        qm.sendOk("你還沒有帶來#b#t" + ITEM + "##k。");
        qm.dispose();
        return;
    }
    var skill = makerSkill(qm.getJob());
    qm.gainItem(ITEM, -1);
    // 不會降低已經學到的等級
    qm.teachSkill(skill, Math.max(LEVEL, qm.getPlayer().getLearnedSkillLevel(skill)), 3);
    qm.forceCompleteQuest();
    qm.sendOk("嗯…這個結晶做得不錯。看來你已經掌握要領了，現在可以製作更困難的物品。#b強化合成#k提升到 2 級！");
    qm.dispose();
}

function makerSkill(job) {
    if (job >= 1000 && job < 2000) {
        return 10001007;
    }
    if (job == 2001 || (job >= 2200 && job <= 2218)) {
        return 20011007;
    }
    if (job >= 2000 && job <= 2112) {
        return 20001007;
    }
    if (job >= 3000 && job <= 3512) {
        return 30001007;
    }
    return 1007;
}
