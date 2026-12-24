/*
 * 任務 21740「被搶走的天空之城封印石」。完成時莉琳教猛擲之矛。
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
        qm.sendNext("什麼？#m200000000#的封印石被黑色翅膀搶走了？");
    } else if (status == 1) {
        qm.askAcceptDecline("這件事情最好也告訴#b#p1201000##k。可以去一趟#b#m140000000##k嗎？");
    } else if (status == 2) {
        qm.forceStartQuest();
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
        qm.sendNext("#m200000000#的封印石被搶走了嗎？沒關係，已經知道黑色翅膀要的是封印石，而且也確認了封印石不只一個，下次再努力就可以了。");
    } else if (status == 1) {
        qm.sendNextPrev("對了，我剛解讀出一個新的技能，請收下吧。");
    } else if (status == 2) {
        qm.forceCompleteQuest();
        qm.teachSkill(21100004, 0); // 猛擲之矛，已學的等級會保留
        qm.aranTutInstructionalBubble("Effect/BasicEff.img/AranGetSkill");
        qm.sendNext("#b(想起了猛擲之矛技能！)#k");
        qm.dispose();
    } else {
        qm.dispose();
    }
}
