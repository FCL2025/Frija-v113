/*
 * 任務 21734「傀儡師的痕跡」：傀儡師 9300346 由 npc/1063017 叫出來。
 * 經驗值 WZ 沒有寫（Act 是空的），參考開源的國際服腳本 (Cosmic)。
 */
var status = -1;

function start(mode, type, selection) {
    if (mode == 1) {
        status++;
    } else {
        if (status == 2) {
            qm.sendNext("嗯？ 喂喂，怎麼這樣？ 大陸最高情報商人得到的最新消息！ 可以相信的。");
            qm.dispose();
            return;
        }
        status--;
    }
    if (status == 0) {
        qm.sendNext("忙嗎，英雄大人？ 這段期間，我用所有的方法打聽了維多利亞島當中，找到了有趣的情報。 就是關於 #o9300346#的…");
    } else if (status == 1) {
        qm.sendNextPrev("知道嗎？ 自從英雄大人教訓 #o9300346#後，火獨眼獸洞穴不是沒動靜了嗎？ #o9300346# 傢伙，好像在其他地方安置了居處。");
    } else if (status == 2) {
        qm.askAcceptDecline("看見#o9300346#進在#m105040300#裡的#b#m105040200##k的#b小木屋#k情報。應該是事實，馬上去把#r#o9300346##k打倒吧。");
    } else if (status == 3) {
        qm.forceStartQuest();
        qm.sendNext("打倒#o9300346#之後回來吧，還有一個你聽到了一定高興的消息。呵呵… 可以期待的哦。");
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
        qm.sendSimple("看來打倒了#o9300346#… 怎麼是不高興的表情啊？發生什麼事了？#b#L0#(告訴了根本就沒有關於#t4032323#的情報。)#l\n#k");
    } else if (status == 1) {
        qm.sendNextPrev("啊哈！ 是那個啊， 哈哈哈… 是那個的話不用擔心。");
    } else if (status == 2) {
        qm.forceCompleteQuest();
        qm.gainExp(12500);
        qm.dispose();
    } else {
        qm.dispose();
    }
}
