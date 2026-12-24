/*
 * 危險的資料商店（910400000）裡的特魯
 * 任務 21733「奇怪的情報收集」：假的特魯其實是傀儡師 9300345，在這裡叫出來。
 * 記錄 21762：1 = 已經出現，2 = 已經打倒（由 portal/enterInfo 或再點一次這個 NPC 改成 2）。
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
    var state = cm.getQuestRecord(21762).getCustomData();
    if (!cm.isQuestActive(21733) || state == "2" || cm.haveMonster(9300345)) {
        cm.dispose();
        return;
    }
    if (state == "1") {
        cm.forceStartQuest(21762, "2");
        cm.sendOk("#b(傀儡師逃走了。離開這裡再進來一次，看看真的#p1002104#在不在吧。)#k");
        cm.dispose();
        return;
    }
    if (status == 0) {
        cm.sendNextS("#b(這個人不是#p1002104#！是黑色翅膀變身的，這是傀儡師的陷阱！)#k", 3);
    } else {
        cm.forceStartQuest(21762, "1");
        cm.spawnMob(9300345, 200, 100);
        cm.dispose();
    }
}
