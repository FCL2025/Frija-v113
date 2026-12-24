/*
 * 任務 21742「空白的卷軸」：用 21743 做的特殊墨水 (4032342) 復原字畫 (4220151)。
 * 字畫的進度由客戶端與 NPCHandler.useItemQuest 記在 21763，每瓶 100，復原完成是 800；
 * 記錄要先開始，伺服器才會收墨水。經驗值 WZ 沒有寫（Act 是空的），參考開源的國際服腳本 (Cosmic)。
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
        qm.sendNext("黑色翅膀？啊，你是說#r#o9300351##k嗎？不久前那個男子把#b#t4220151##k交給了我，要我好好保管。");
    } else if (status == 1) {
        qm.sendNextPrev("可是…我不小心把#t4220151#弄濕了，上面的內容全都不見了。這可怎麼辦才好…");
    } else if (status == 2) {
        qm.askAcceptDecline("你可以幫我復原#t4220151#嗎？復原之後，就能知道上面寫了些什麼。#b畫師 #p2091008##k應該知道復原的方法。");
    } else if (status == 3) {
        if (!qm.haveItem(4220151, 1)) {
            if (!qm.canHold(4220151, 1)) {
                qm.sendNext("其他欄空間不足，請先整理一下背包。");
                qm.dispose();
                return;
            }
            qm.gainItem(4220151, 1);
        }
        qm.forceStartQuest(21763, "0");
        qm.forceStartQuest();
        qm.sendNext("那就拜託你了。#b#p2091008##k也在#m250000000#，去問問看吧。");
        qm.dispose();
    } else {
        qm.dispose();
    }
}

function end(mode, type, selection) {
    // 伺服器不檢查 infoex
    if (!qm.haveItem(4220151, 1) || (parseInt(qm.getQuestRecord(21763).getCustomData()) || 0) < 800) {
        qm.sendNext("#t4220151#還沒有復原呢。去找#b#p2091008##k製作#b#t4032342##k，再打開#t4220151#倒上去吧。");
        qm.dispose();
        return;
    }
    if (mode == 1) {
        status++;
    } else {
        status--;
    }
    if (status == 0) {
        qm.sendNext("喔喔！#t4220151#完全復原了！讓我看看…");
    } else if (status == 1) {
        qm.sendNextPrev("嗯…這內容不太尋常。不過多虧有你，總算知道上面寫了些什麼。真的非常感謝！");
    } else if (status == 2) {
        qm.gainItem(4220151, -1);
        qm.removeAll(4032342);
        qm.forceCompleteQuest();
        qm.gainExp(10000);
        qm.dispose();
    } else {
        qm.dispose();
    }
}
