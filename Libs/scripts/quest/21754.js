/*
 * 任務 21754「另一個封印石的情報」：弓箭手培訓中心裡的是假的赫麗娜 (portal/enterAchter、npc/1204032)，
 * 打倒變身術師之後 21765 的記錄是 2，才能跟真的赫麗娜接任務。交任務沒有腳本。
 */
var status = -1;

function start(mode, type, selection) {
    // 伺服器不檢查 infoex
    if (qm.getQuestRecord(21765).getCustomData() != "2") {
        qm.dispose();
        return;
    }
    if (mode == 1) {
        status++;
    } else {
        if (status == 1) {
            qm.dispose();
            return;
        }
        status--;
    }
    if (status == 0) {
        qm.sendNext("狂狼勇士……我就知道，總有一天你會來找我的。");
    } else if (status == 1) {
        qm.askAcceptDecline("這就是我答應要交給你的#b#t4032328##k。你願意收下嗎？");
    } else if (status == 2) {
        if (!qm.haveItem(4032328, 1)) {
            if (!qm.canHold(4032328, 1)) {
                qm.sendNext("其他欄空間不足，請先整理一下背包。");
                qm.dispose();
                return;
            }
            qm.gainItem(4032328, 1);
        }
        qm.forceStartQuest();
        qm.sendNext("把信交給#b#p1002104##k吧。");
        qm.dispose();
    } else {
        qm.dispose();
    }
}

function end(mode, type, selection) {
    qm.dispose();
}
