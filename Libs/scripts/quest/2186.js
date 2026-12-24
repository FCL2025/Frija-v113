/*
 * 任務 2186「尋找眼鏡」：在鯨魚號碼頭監視塔的草叢 (1094002~1094006) 找到安培爾的眼鏡。
 * 沒有 startscript，接任務時伺服器也會呼叫 end，那時任務還沒開始。
 * Act 沒有獎勵，所以收眼鏡和發獎勵都在這裡。
 */
var status = -1;

function start(mode, type, selection) {
    qm.dispose();
}

function end(mode, type, selection) {
    if (qm.getQuestStatus(2186) != 1) {
        qm.forceStartQuest();
        qm.dispose();
        return;
    }
    if (mode != 1) {
        qm.dispose();
        return;
    }
    status++;
    if (status == 0) {
        qm.sendNext("我的眼鏡在哪裡，啊找到了！謝謝你^^\r\n\r\n#fUI/UIWindow.img/QuestIcon/4/0#\r\n#v2030019# 10 #t2030019#\r\n\r\n#fUI/UIWindow.img/QuestIcon/8/0#  1700 經驗值");
    } else {
        if (!qm.haveItem(4031853, 1)) {
            qm.sendOk("我的眼鏡鏡架是黑色的。請一定幫我找到。");
        } else if (!qm.canHold(2030019, 10)) {
            qm.sendOk("你的消耗欄空間不足，請先空出一格再來找我。");
        } else {
            qm.gainItem(4031853, -1);
            qm.gainItem(2030019, 10);
            qm.gainExp(1700);
            qm.forceCompleteQuest();
        }
        qm.dispose();
    }
}
