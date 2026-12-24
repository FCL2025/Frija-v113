/*
 * 任務 21757「女皇的策士那因哈特」：把莉琳的信件 (4032330) 交給那因哈特。獎勵與收回信件由 Act.img 處理。
 */
var status = -1;

function start(mode, type, selection) {
    qm.dispose();
}

function end(mode, type, selection) {
    // 沒有 startscript 但有 endscript：接任務時伺服器會直接呼叫 end()，這時任務還沒開始 (信件已由 Act.img 給予)
    if (qm.getQuestStatus(21757) == 0) {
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
        qm.sendNext("想見女皇？女皇很忙，有什麼事情就跟我說吧。…這封信是？");
    } else if (status == 1) {
        qm.sendNextPrev("#b(把信件交給#p1101002#，並說明了黑色翅膀與封印石的事情。)#k");
    } else if (status == 2) {
        qm.sendNextPrev("黑色翅膀正在找#m130000000#的封印石？…我知道了，信我就收下了，我會好好檢討這件事。\r\n#b(他好像不太相信的樣子…)#k");
    } else if (status == 3) {
        qm.completeQuest(21757);
        qm.dispose();
    } else {
        qm.dispose();
    }
}
