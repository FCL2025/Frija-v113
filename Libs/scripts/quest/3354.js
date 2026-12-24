/*
 * 任務 3354「特力的藥」：在過去的記憶 926120200 跟特力對話，然後去找卡帕萊特協會長交任務 (Act.img 獎勵)。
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
        qm.sendNext("我的研究毫無進展…不過，為#b#p2111005##k進行的另一項研究終於成功了！");
    } else if (status == 1) {
        qm.sendNextPrev("這是可以治癒#p2111005#的藥。只要她能夠恢復健康，我就感到十分滿足了。");
    } else if (status == 2) {
        qm.sendNextPrev("#b(為#p2111005#製作的藥？#p2111002#的家裡已經沒有其他可疑的東西了，曾經搜索過他家的卡帕萊特協會#p2111001#應該知道些什麼吧！)#k");
    } else if (status == 3) {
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
