/*
 * 任務 3452「機器章魚是外星生物？」：把章魚鑰匙圈 (4000099) 交給金博士 (2050001)。
 * 沒有 startscript，接任務時伺服器也會呼叫 end，那時任務還沒開始。
 * Act 是空的，獎勵由原廠腳本決定，這裡照其他 OdinMS 系伺服器的同一支腳本。
 */
var status = -1;

function start(mode, type, selection) {
    qm.dispose();
}

function end(mode, type, selection) {
    if (qm.getQuestStatus(3452) != 1) {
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
        qm.sendNext("喔~這就是#b#t4000099##k！有了它，應該就能查出#o3230302#和外星人之間的關係了。這些#b#t2000011##k是我的一點心意，請收下吧。\r\n\r\n#fUI/UIWindow.img/QuestIcon/4/0#\r\n#v2000011# 50 #t2000011#\r\n\r\n#fUI/UIWindow.img/QuestIcon/8/0#  8000 經驗值");
    } else {
        if (!qm.haveItem(4000099, 1)) {
            qm.sendOk("你現在還沒拿到章魚鑰匙圈嗎？東西在機器章魚手上喔！");
        } else if (!qm.canHold(2000011, 50)) {
            qm.sendOk("你的消耗欄空間不足，請先空出一格再來找我。");
        } else {
            qm.gainItem(4000099, -1);
            qm.gainItem(2000011, 50);
            qm.gainExp(8000);
            qm.forceCompleteQuest();
        }
        qm.dispose();
    }
}
