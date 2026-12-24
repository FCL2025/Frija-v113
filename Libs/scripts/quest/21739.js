/*
 * 任務 21739「前往封印庭園的路」：portal/enterNepenthes 送到 920030000，並在封印庭園叫出巨人 9300348。
 * 經驗值 WZ 沒有寫（Act 是空的），參考開源的國際服腳本 (Cosmic)。
 */
var status = -1;

function start(mode, type, selection) {
    qm.dispose();
}

function end(mode, type, selection) {
    // 沒有 startscript 但有 endscript：接任務時伺服器會直接呼叫 end()，這時任務還沒開始
    if (qm.getQuestStatus(21739) == 0) {
        qm.forceStartQuest();
        qm.dispose();
        return;
    }
    if (mode == 1) {
        status++;
    } else {
        status--;
    }
    if (status == 0) {
        qm.sendNext("打倒#o9300348#了嗎？……封印石卻被黑色翅膀的#b#o9300349##k搶走了……");
    } else if (status == 1) {
        qm.sendNextPrev("對不起，封印石有什麼作用，我也不清楚。");
    } else if (status == 2) {
        qm.forceCompleteQuest();
        qm.gainExp(29500);
        qm.dispose();
    } else {
        qm.dispose();
    }
}
