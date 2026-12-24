/*
 * 封印寺院的入口（250020300 的柱子）
 * 任務 21747「抓住影子武士！」：說出暗號就能進入 925040100，影子武士 9300351 在這裡叫出來。
 */
var map = 925040100;

function start() {
    if (!cm.isQuestActive(21747)) {
        cm.sendOk("柱子上寫著#b入口#k。");
        cm.dispose();
        return;
    }
    cm.sendGetText("柱子上寫著#b入口#k。若想進入，#b就要說出暗號#k。");
}

function action(mode, type, selection) {
    if (mode != 1) {
        cm.dispose();
        return;
    }
    if (cm.getText().trim() != "道可道非常道") {
        cm.sendOk("什麼事也沒有發生……暗號好像不對。");
    } else if (cm.getPlayerCount(map) > 0) {
        cm.sendOk("現在裡面有別人，請稍後再來。");
    } else {
        cm.resetMap(map);
        if (cm.getQuestRecord(21747).getMobKills(9300351) == 0) {
            cm.spawnMobOnMap(9300351, 1, 700, 40, map);
        }
        cm.warp(map, 0);
    }
    cm.dispose();
}
