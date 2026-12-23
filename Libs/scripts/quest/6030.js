/*
 * 卡森的煉金術課程（強化合成）
 * 結束 NPC：卡森（2111000）
 *
 * 任務 6029 的紀錄有三個數字，依序是煉金術、科學、操作課程，上完一門就把那一個改成 1，
 * 三個都是 1 才能結業。伺服器在接下任務時也會呼叫 end，這時任務還沒開始。
 */
var COURSE = 0;
var LINES = [
    "是#b#p2110004##k叫你來的？好，煉金術的基礎就由我來講解。",
    "煉金術不是魔法，不可能憑空變出東西來。想要得到什麼，就必須付出價值相同的東西。",
    "也就是說，物質的總量不會改變，只是用一種東西去#b交換#k另一種東西。「不能無中生有」說的就是這個道理。"
];
var status = -1;

function start(mode, type, selection) {
    qm.dispose();
}

function end(mode, type, selection) {
    if (qm.getQuestStatus(6030) != 1) {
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
    qm.sendOk("記住了嗎？煉金術的基本概念是#b交換#k。這門課就到這裡，剩下的課程也要認真聽。");
}
