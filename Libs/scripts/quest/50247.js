/*
 * 任務 50247「適合的打獵場資訊 (20~25等級)」：莉琳介紹打獵場，並把人送到其中隨機一個。
 */
var status = -1;
var maps = [260020500, 260020600, 260010201];

function start(mode, type, selection) {
    if (mode != 1) {
        qm.sendNext("嗯…？一個人可以嗎…？那，請小心……");
        qm.dispose();
        return;
    }
    status++;
    if (status == 0) {
        qm.sendYesNo("要介紹給你適合20~25等級的打獵場嗎…？");
    } else if (status == 1) {
        qm.sendYesNo("20~25等級的話，推薦#m260020500#、#m260020600#、#m260010201#…現在要移動嗎？移動到介紹給你3個地圖中隨機一個。");
    } else {
        if (qm.getEventInstance() != null) {
            qm.sendNext("現在的地方不能移動，請離開之後再試一次。");
            qm.dispose();
            return;
        }
        qm.forceCompleteQuest();
        qm.warp(maps[Math.floor(Math.random() * maps.length)], 0);
        qm.dispose();
    }
}

function end(mode, type, selection) {
    qm.dispose();
}
