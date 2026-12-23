/*
 * 史丹的操作課程（強化合成）
 * 結束 NPC：史丹（2110004）
 *
 * 任務 6029 的紀錄有三個數字，依序是煉金術、科學、操作課程，上完一門就把那一個改成 1，
 * 三個都是 1 才能結業。伺服器在接下任務時也會呼叫 end，這時任務還沒開始。
 */
var COURSE = 2;
var LINES = [
    "準備好了嗎？看仔細了，現在開始示範物品的強化合成過程。",
    "首先準備好材料和怪物結晶，再依照要做的物品選擇煉成法則。武器、防具和飾品適用的法則都不一樣。",
    "像耳環這種掛在身上的小東西，適用的是#b重力的煉成法則#k。用錯了法則，做出來的就只是廢物。"
];
var status = -1;

function start(mode, type, selection) {
    qm.dispose();
}

function end(mode, type, selection) {
    if (qm.getQuestStatus(6032) != 1) {
        qm.forceStartQuest();
        qm.dispose();
        return;
    }
    if (mode == -1) {
        qm.dispose();
        return;
    }
    status += mode == 1 ? 1 : -1;
    if (status < 0) {
        qm.dispose();
    } else if (status == 0) {
        qm.sendNext(LINES[0]);
    } else if (status < LINES.length) {
        qm.sendNextPrev(LINES[status]);
    } else {
        finish();
        qm.dispose();
    }
}

function finish() {
    if (qm.getQuestStatus(6029) != 1) {
        qm.sendOk("你還不是#b#p2110004##k的學生，先去找他吧。");
        return;
    }
    var record = qm.getQuestRecord(6029);
    var done = record.getCustomData();
    if (done == null || done.length() != 3) {
        done = "000";
    }
    record.setCustomData(done.substring(0, COURSE) + "1" + done.substring(COURSE + 1));
    qm.getPlayer().updateQuest(record, true);
    qm.forceCompleteQuest();
    qm.sendOk("強化合成耳環用的是#b重力的煉成法則#k，不要忘了！三門課都上完以後，再來找我接受測驗。");
}
