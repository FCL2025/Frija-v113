/*
 * 失蹤煉金術士的家 (261000001) 的畫框，任務 3322「菲莉亞的墜飾」：裡面藏著銀製墜飾 (4031697)。
 */
function start() {
    if (cm.isQuestActive(3322) && !cm.haveItem(4031697, 1)) {
        if (cm.canHold(4031697, 1)) {
            cm.gainItem(4031697, 1);
            cm.sendOk("#b(在畫框的後面找到了#t4031697#！)#k");
        } else {
            cm.sendOk("#b(畫框的後面有東西，但是其他欄沒有空間了。)#k");
        }
    } else {
        cm.sendOk("#b(佈滿灰塵的畫框。)#k");
    }
    cm.dispose();
}
