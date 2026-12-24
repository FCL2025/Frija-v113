/*
 * 任務 21735「維多利亞島的封印石」：封印石 (4032323) 交給莉琳。
 * 有腳本的任務不會執行 Act.img，所以封印石在這裡給、也在這裡收。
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
        qm.sendNext("#b#t4032323##k的事不用擔心。受到#o9300346#的攻擊之後，我動用所有的情報翻遍了整個維多利亞島，終於找到了！");
    } else if (status == 1) {
        qm.askAcceptDecline("不過由我來保管會比較危險，還是放在島上最好，#b#m140000000##k應該很安全。英雄大人，可以幫我把#b#t4032323##k交給#b#p1201000##k嗎？");
    } else if (status == 2) {
        if (!qm.haveItem(4032323, 1)) {
            if (!qm.canHold(4032323, 1)) {
                qm.sendNext("其他欄空間不足，請先整理一下背包。");
                qm.dispose();
                return;
            }
            qm.gainItem(4032323, 1);
        }
        qm.forceStartQuest();
        qm.sendNext("那就拜託了，把#b#t4032323##k交給#b#m140000000##k的#b#p1201000##k吧。");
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
        qm.sendNext("對於黑色翅膀的行動從真實叔叔那裡一直聽說了，前段時間也被襲擊了，你怎麼樣啊？ 嗯？ 這是… 這就是 #t4032323#嗎？ 結果還是被真實叔叔比他們先找到了#t4032323#。");
    } else if (status == 1) {
        qm.sendNextPrev("不知道這個寶石會做什麼作用… 肯定的是這個跟黑魔法師有關聯的事實罷了，有傢伙的盯著，我們也要一直守護著這個。不管發生什麼事得要變得強大。");
    } else if (status == 2) {
        if (!qm.haveItem(4032323, 1)) {
            qm.sendNext("…？ 什麼事情？ 修煉完成了？ #o9300346#還活著更要努力修煉啊… 去#b真實叔叔#k那裡請求幫助吧。");
            qm.dispose();
            return;
        }
        qm.gainItem(4032323, -1);
        qm.forceCompleteQuest();
        qm.gainExp(6037);
        qm.teachSkill(21100005, 0); // 連環吸血，已學的等級會保留
        qm.aranTutInstructionalBubble("Effect/BasicEff.img/AranGetSkill");
        qm.sendNext("這是剛解讀出來的技能，請收下吧。\r\n\r\n#b(想起了連環吸血技能！)#k");
        qm.dispose();
    } else {
        qm.dispose();
    }
}
