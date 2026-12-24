/*
 * 寵物公園（100000202）的草叢，巴特斯的紙條 (4031921) 就藏在這裡。
 * 任務 4646「證明身為訓練師的能力」。旁邊的 9102101 都是假的。
 */
var status = -1;

function start() {
    if (!cm.isQuestActive(4646)) {
        cm.sendOk("#b(什麼都沒有。)#k");
        cm.dispose();
    } else if (cm.haveItem(4031921)) {
        cm.sendOk("#b(紙條已經拿到了，回去找#p1012006#吧。)#k");
        cm.dispose();
    } else {
        cm.sendYesNo("#b(草叢裡好像藏著什麼東西。要拉出來看看嗎？)#k");
    }
}

function action(mode, type, selection) {
    if (mode != 1) {
        cm.sendOk("#b(沒有去碰草叢裡的東西。)#k");
    } else if (!cm.canHold(4031921, 1)) {
        cm.sendOk("你的其他欄空間不足，請先空出一格再來。");
    } else {
        cm.gainItem(4031921, 1);
        cm.sendOk("#b(找到#p1012006#藏起來的紙條了！)#k");
    }
    cm.dispose();
}
