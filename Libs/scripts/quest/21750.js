/*
 * 任務 21750「記得的人」：在艾靈森林的亞泰爾營地自動出現，到營地會議場找赫麗娜。
 */
var status = -1;

function start(mode, type, selection) {
    qm.dispose();
}

function end(mode, type, selection) {
    // 沒有 startscript 但有 endscript：接任務時伺服器會直接呼叫 end()，這時任務還沒開始
    if (qm.getQuestStatus(21750) == 0) {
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
        qm.sendNext("狂狼勇士！真的是你嗎？你還活著！");
    } else if (status == 1) {
        qm.sendNextPrevS("#b(告訴她自己什麼都不記得了。)#k", 2);
    } else if (status == 2) {
        qm.sendNextPrev("什麼都不記得了嗎……不過，只要你還活著就好。");
    } else if (status == 3) {
        qm.forceCompleteQuest();
        qm.dispose();
    } else {
        qm.dispose();
    }
}
