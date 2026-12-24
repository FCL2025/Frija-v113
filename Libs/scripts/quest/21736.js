/*
 * 任務 21736「調查天空之城」。交任務沒有腳本。
 */
var status = -1;

function start(mode, type, selection) {
    if (mode == 1) {
        status++;
    } else {
        if (status == 2) {
            qm.dispose();
            return;
        }
        status--;
    }
    if (status == 0) {
        qm.sendNext("好久不見了，英雄大人。期間等級升了不少啊？ 看來努力修煉了啊，勤奮啊，像英雄的出色的表現啊。 #p1201000#是不是很高興？");
    } else if (status == 1) {
        qm.sendNextPrev("啊，現在不是說這個的時候。情報收集範圍只在維多利亞島覺得不足，為了擴大開始調查了艾納斯大陸 。 最初是 #b#m200000000##k但找對了。");
    } else if (status == 2) {
        qm.askAcceptDecline("艾納斯大陸的#m200000000#裡發生一些奇怪的事情。跟玩偶不一樣，但氣氛有點怪異好像跟黑色翅膀有關聯。去#m200000000#吧。");
    } else if (status == 3) {
        qm.forceStartQuest();
        qm.dispose();
    } else {
        qm.dispose();
    }
}

function end(mode, type, selection) {
    qm.dispose();
}
