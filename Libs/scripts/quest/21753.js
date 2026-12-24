/*
 * 任務 21753「被搶走的艾靈森林的封印石」：進圖書館時 (portal/enterWarehouse) 封印石已經被紳士拿走，21764 的記錄變成 1。
 * 交任務沒有腳本。
 */
var status = -1;

function start(mode, type, selection) {
    // 伺服器不檢查 infoex
    if (qm.getQuestRecord(21764).getCustomData() != "1") {
        qm.sendNext("封印石就在#b#m300000011##k，用上方的傳送點就可以進去。");
        qm.dispose();
        return;
    }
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
        qm.sendNext("封印石被黑色翅膀的#o9300353#拿走了？……我這裡還有一封與封印石有關的信，可是沒辦法現在交給你，因為#b我們已經不在同一個時間帶了#k。");
    } else if (status == 1) {
        qm.askAcceptDecline("不過，我是能夠活很長時間的妖精，會把信留到屬於你的時間帶。離開艾靈森林，#b在你原本的時間來見我#k，好嗎？");
    } else if (status == 2) {
        qm.forceStartQuest();
        qm.sendNext("我會一直等你的，狂狼勇士。#b在你的時間帶重新找我吧#k。那時候肯定也會等你的，為了守約…");
        qm.dispose();
    } else {
        qm.dispose();
    }
}

function end(mode, type, selection) {
    qm.dispose();
}
