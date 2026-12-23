/*
 * 秀茲的科學課程（強化合成）
 * 結束 NPC：秀茲（2012017）
 *
 * 任務 6029 的紀錄有三個數字，依序是煉金術、科學、操作課程，上完一門就把那一個改成 1，
 * 三個都是 1 才能結業。伺服器在接下任務時也會呼叫 end，這時任務還沒開始。
 */
var COURSE = 1;
var LINES = [
    "你就是#b#p2110004##k介紹來的學生吧？那我們就直接開始科學理論課程。",
    "法則、公式和實驗當然都很重要，但是光靠背誦，沒有辦法把科學運用在煉金術上。",
    "要讓煉金術和科學結合，最重要的是#b理解#k。理解了材料的性質和原理，才知道該怎麼把它們合在一起。"
];
var status = -1;

function start(mode, type, selection) {
    qm.dispose();
}

function end(mode, type, selection) {
    if (qm.getQuestStatus(6031) != 1) {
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
    qm.sendOk("不要忘記，和科學相結合時最重要的是#b理解#k。我的課程就到這裡。");
}
