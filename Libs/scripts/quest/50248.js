/*
 * 任務 50248「適合的打獵場資訊4 (25~30等級)」：莉琳介紹打獵場，並把人送到其中隨機一個。
 */
var status = -1;
var maps = [105070100, 260020610, 260020620, 105070001];

function start(mode, type, selection) {
    if (mode != 1) {
        qm.sendNext("嗯…？一個人可以嗎…？那，請小心……");
        qm.dispose();
        return;
    }
    status++;
    if (status == 0) {
        qm.sendYesNo("要介紹給你適合25~30等級的打獵場嗎…？");
    } else if (status == 1) {
        qm.sendYesNo("25~30等級的話，推薦#m105070100#、#m260020610#、#m260020620#、#m105070001#…現在要移動嗎？移動到介紹給你4個地圖中隨機一個。");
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
