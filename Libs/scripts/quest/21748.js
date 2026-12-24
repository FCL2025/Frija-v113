/*
 * 任務 21748「被搶走的武陵封印石」。完成時莉琳教突刺之矛。
 * 經驗值 WZ 沒有寫（Act 是空的），參考開源的國際服腳本 (Cosmic)。
 */
var status = -1;

function start(mode, type, selection) {
    qm.dispose();
}

function end(mode, type, selection) {
    // 沒有 startscript 但有 endscript：接任務時伺服器會直接呼叫 end()，這時任務還沒開始
    if (qm.getQuestStatus(21748) == 0) {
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
        qm.sendNext("#m250000000#的封印石也被搶走了嗎……不過，把封印石帶到村莊的人如果是英雄們，只要多研究有關英雄的事情，就會瞭解封印石。光是知道這一點就已經足夠了。");
    } else if (status == 1) {
        qm.sendNextPrev("還有，我又解讀出一個新的技能，請收下吧。");
    } else if (status == 2) {
        qm.forceCompleteQuest();
        qm.gainExp(20000);
        qm.teachSkill(21100002, 0); // 突刺之矛，已學的等級會保留
        qm.aranTutInstructionalBubble("Effect/BasicEff.img/AranGetSkill");
        qm.sendNext("#b(想起了突刺之矛技能！)#k");
        qm.dispose();
    } else {
        qm.dispose();
    }
}
