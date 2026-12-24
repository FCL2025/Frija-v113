/*
 * 任務 3321「失蹤的煉金術士─特力」：在過去的記憶 926120200 跟特力對話，然後回到派溫那裡交任務 (Act.img 獎勵)。
 * 這張地圖沒有出口，所以說完就送回 261020401。
 */
var status = -1;

function start(mode, type, selection) {
    if (mode == 1) {
        status++;
    } else {
        status--;
    }
    if (status == 0) {
        qm.sendNext("我在這裡進行研究…只要這項研究成功，一定可以幫助更多的人…");
    } else if (status == 1) {
        qm.sendNextPrev("最近一直埋首於研究，很少回家，對我的妻子#b#p2111004##k真是過意不去…");
    } else if (status == 2) {
        qm.sendNextPrev("所以我做了一個刻有雪原玫瑰的#b銀製墜飾#k，想要送給#p2111004#。現在先把它藏在家裡，不曉得她會不會喜歡…");
    } else if (status == 3) {
        qm.sendNextPrev("#b(看似憂鬱，但又顯得冷靜的#p2111002#，看起來不像是會用實驗來危害大家的人。四周的景象漸漸模糊了…回去找#p2111006#吧。)#k");
    } else if (status == 4) {
        qm.forceStartQuest();
        qm.warp(261020401, 0);
        qm.dispose();
    } else {
        qm.dispose();
    }
}

function end(mode, type, selection) {
    qm.dispose();
}
