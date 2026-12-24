/*
 * 潔淨的樹根（101010103 大木林之巔）
 * 任務 20716「很可疑的艾溫！」：在這裡取得清澈的樹脂 (4032142)。
 */
function start() {
    if (cm.isQuestActive(20716) && !cm.haveItem(4032142, 1)) {
        if (cm.canHold(4032142, 1)) {
            cm.gainItem(4032142, 1);
            cm.sendOk("#b(樹根流出了清澈的樹脂，小心地收集起來了。)#k");
        } else {
            cm.sendOk("其他欄空間不足，請先整理一下背包。");
        }
    } else {
        cm.sendOk("#b(聞到了一股樹木的香味。)#k");
    }
    cm.dispose();
}
