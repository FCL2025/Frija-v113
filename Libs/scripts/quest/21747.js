/*
 * 任務 21747「抓住影子武士！」：在 250020300 的柱子 (npc/2091009) 說出暗號，進入 925040100。
 * 經驗值 WZ 沒有寫（Act 是空的），參考開源的國際服腳本 (Cosmic)。
 */
var status = -1;

function start(mode, type, selection) {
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
        qm.sendNext("#m250000000#的封印石在#b#m925040100##k，入口就在#b#m250020300##k裡的一根柱子上。");
    } else if (status == 1) {
        qm.askAcceptDecline("找到#b寫著入口的柱子#k，說出暗號就能進去。暗號是#b道可道非常道#k。你願意去阻止#r#o9300351##k嗎？");
    } else if (status == 2) {
        qm.forceStartQuest();
        qm.sendNext("千萬別忘了，暗號是#b道可道非常道#k。打倒#r#o9300351##k之後再回來找我。");
        qm.dispose();
    } else {
        qm.dispose();
    }
}

function end(mode, type, selection) {
    if (mode == 1) {
        status++;
    } else {
        status--;
    }
    if (status == 0) {
        qm.sendNext("打倒#o9300351#了嗎？……封印石卻被另一個黑色翅膀的成員搶走了？");
    } else if (status == 1) {
        qm.sendNextPrev("那個封印石有什麼用途，我也不知道。#m250000000#不會有什麼事情的，你不用擔心。");
    } else if (status == 2) {
        qm.forceCompleteQuest();
        qm.gainExp(16000);
        qm.dispose();
    } else {
        qm.dispose();
    }
}
