/*
 * 意外的結果（強化合成）
 * 結束 NPC：史丹（2110004）
 *
 * 帶著 4031980 回來，強化合成就升到 3 級。伺服器在接下任務時也會呼叫 end，這時任務還沒開始。
 */
var ITEM = 4031980;
var LEVEL = 3;
var status = -1;

function start(mode, type, selection) {
    qm.dispose();
}

function end(mode, type, selection) {
    if (qm.getQuestStatus(6036) != 1) {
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
    qm.sendOk("這…這是真的#b#t4031980##k！？你居然做出來了！我已經沒有東西可以教你了。#b強化合成#k提升到 3 級！");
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
