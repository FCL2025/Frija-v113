/*
 * 黑魔法師的研究室 (261040000) 的魔法陣中央，任務 3345「暗黑巫師的魔法陣」：
 * 三個魔法陣都發動後放入三個魔法石，任務記錄變成 4 (Check.img 的 infoex) 就能回報。
 */
function start() {
    if (cm.isQuestActive(3345)) {
        var step = parseInt(cm.getQuestRecord(3345).getCustomData()) || 0;
        if (step == 3) {
            if (cm.haveItem(4031739, 1) && cm.haveItem(4031740, 1) && cm.haveItem(4031741, 1)) {
                cm.gainItem(4031739, -1);
                cm.gainItem(4031740, -1);
                cm.gainItem(4031741, -1);
                cm.forceStartQuest(3345, "4");
                cm.sendOk("#b(魔法石的力量流入了魔法陣，魔法陣漸漸恢復安定。回去告訴#p2020005#吧。)#k");
            } else {
                cm.sendOk("#b(需要#t4031739#、#t4031740#與#t4031741#。)#k");
            }
        } else if (step < 3) {
            cm.sendOk("#b(什麼事都沒有發生。要先依照順序發動上面、左邊、右邊的魔法陣。)#k");
        }
    }
    cm.dispose();
}
