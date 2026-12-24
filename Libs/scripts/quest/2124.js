/*
 * 任務 2124「沙影團的補給品」：波達 (2012019) 的盒子 (4031619) 交給艾里斯卡 (2101002)。
 * 接任務時 Act.img 已經給了盒子；完成那一側是空的，所以在這裡收回。寫法同 2126。
 */
var status = -1;

function start(mode, type, selection) {
    qm.dispose();
}

function end(mode, type, selection) {
    // 沒有 startscript 但有 endscript：接任務時伺服器會直接呼叫 end()，這時任務還沒開始
    if (qm.getQuestStatus(2124) == 0) {
        qm.forceStartQuest();
        qm.dispose();
        return;
    }
    if (mode == 1) {
        status++;
    } else {
        status--;
    }
    if (status == 0) {
        qm.sendNext("這是……從#m200000000#的#b#p2012019##k那裡得到的#b#t4031619##k！謝謝你特地帶過來。");
    } else if (status == 1) {
        if (!qm.haveItem(4031619, 1)) {
            qm.sendNext("你應該有東西要交給我吧？就是從#m200000000#的#p2012019#手中得到的東西啊！");
            qm.dispose();
            return;
        }
        qm.gainItem(4031619, -1);
        qm.forceCompleteQuest();
        qm.dispose();
    } else {
        qm.dispose();
    }
}
