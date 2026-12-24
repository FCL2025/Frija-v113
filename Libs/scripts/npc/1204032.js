/*
 * 面臨危險的弓箭手教育園（910050000）裡的赫麗娜
 * 任務 21754「另一個封印石的情報」：假的赫麗娜其實是變身術師 9300355，在這裡叫出來。
 * 記錄 21765：1 = 已經出現，2 = 已經打倒（由 portal/enterAchter 或再點一次這個 NPC 改成 2）。
 * 客戶端比對的是一般任務記錄 (infoNumber)，要用 forceStartQuest(編號, 值)，不能用 updateInfoQuest。
 */
var status = -1;

function start() {
    action(1, 0, 0);
}

function action(mode, type, selection) {
    if (mode == 1) {
        status++;
    } else {
        cm.dispose();
        return;
    }
    var state = cm.getQuestRecord(21765).getCustomData();
    if (!(cm.isQuestFinished(21753) && cm.getQuestStatus(21754) == 0) || state == "2" || cm.haveMonster(9300355)) {
        cm.dispose();
        return;
    }
    if (state == "1") {
        cm.forceStartQuest(21765, "2");
        cm.sendOk("#b(變身術師被打倒了。離開這裡再進來一次，看看真的#p1012100#在不在吧。)#k");
        cm.dispose();
        return;
    }
    if (status == 0) {
        cm.sendNextS("#b(這個人不是#p1012100#！是變身術師假扮的，不能把有關封印石的事告訴他！)#k", 3);
    } else {
        cm.forceStartQuest(21765, "1");
        cm.spawnMob(9300355, 150, 170);
        cm.dispose();
    }
}
