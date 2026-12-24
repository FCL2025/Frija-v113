/*
 * 任務 20710「藏在垃圾桶內的東西」：地鐵一號線的垃圾桶 (npc/1052109、1052110) 給藍水靈玩偶。
 * 交任務沒有腳本，由 Act.img 收玩偶、給經驗值。
 */
var status = -1;

function start(mode, type, selection) {
    if (mode == 1) {
        status++;
    } else {
        if (status == 0) {
            qm.sendNext("什麼？ 你拒絕我嗎？好吧， 你要拒絕就拒絕嚕。我就向 #p1101002#一五一十的報告吧。");
            qm.dispose();
            return;
        }
        status--;
    }
    if (status == 0) {
        qm.askAcceptDecline("其實…我真不敢相信但是你說是騎士團員那就沒辦法了。又沒有其他人可以調查…那就說明這次的任務吧。");
    } else if (status == 1) {
        qm.forceStartQuest();
        qm.sendNext("根據不久前收集到的情報， #b#m103000000# 地鐵內#k有大量可疑的玩偶。這是地鐵站服務員說的所以鐵定是事實。總之這個玩偶就是很可疑…所以把#b#t4032136##k帶來吧。");
    } else if (status == 2) {
        qm.sendNext("地鐵內的玩偶聽說都被地鐵站服務員丟到垃圾桶了，所以翻找 #b垃圾桶#k就可以找到玩偶了。那麼注你好運。");
        qm.dispose();
    } else {
        qm.dispose();
    }
}

function end(mode, type, selection) {
    qm.dispose();
}
