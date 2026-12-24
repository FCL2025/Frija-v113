/*
 * 任務 21738「封印庭園」：聽完占卜就能完成，交任務沒有腳本。
 */
var status = -1;

function start(mode, type, selection) {
    if (mode == 1) {
        status++;
    } else {
        if (status == 3) {
            qm.dispose();
            return;
        }
        status--;
    }
    if (status == 0) {
        qm.sendNext("#o9300347#？#m200000000#不會因為#o9300347#而沉下去的。不過，有個更重要的問題……");
    } else if (status == 1) {
        qm.sendNextPrev("把食人花養得這麼巨大，可能是為了前往#b#m920030001##k……");
    } else if (status == 2) {
        qm.sendNextPrevS("#m920030001#？", 2);
    } else if (status == 3) {
        qm.askAcceptDecline("在告訴你之前，我要先看看你是不是值得信賴的人。讓我占卜你的命運吧。");
    } else if (status == 4) {
        qm.forceStartQuest();
        qm.dispose();
    } else {
        qm.dispose();
    }
}

function end(mode, type, selection) {
    qm.dispose();
}
