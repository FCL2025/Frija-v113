/*
 * 失蹤煉金術士的家 (261000001) 的導管手把 (2111017、2111018、2111019 三個檔案內容相同)，
 * 任務 3339「特力的地下書房」：依 第一個 → 第三個 → 第二個 的順序操作後輸入暗號，就能進入地下書房
 * (同一張地圖的傳送點 1)。順序錯了要從頭開始。進度記在 23339。
 */
var ORDER = [2111017, 2111019, 2111018];
var askPassword = false;

function start() {
    if (cm.isQuestFinished(3339)) {
        cm.warp(261000001, 1);
        cm.dispose();
        return;
    }
    if (!cm.isQuestActive(3339)) {
        cm.sendOk("#b(老舊的導管手把。)#k");
        cm.dispose();
        return;
    }
    var step = parseInt(cm.getInfoQuest(23339)) || 0;
    if (step < 3) {
        if (cm.getNpc() != ORDER[step]) {
            cm.updateInfoQuest(23339, "0");
            cm.sendOk("#b(手把全部轉回原來的位置了。看來操作的順序不對。)#k");
            cm.dispose();
            return;
        }
        step++;
        cm.updateInfoQuest(23339, String(step));
        if (step < 3) {
            cm.sendOk("#b(喀嚓一聲，手把轉動後固定住了。)#k");
            cm.dispose();
            return;
        }
    }
    askPassword = true;
    cm.sendGetText("#b(導管裡傳來了聲音。)#k\r\n請輸入暗號。");
}

function action(mode, type, selection) {
    if (mode == 1 && askPassword) {
        askPassword = false;
        if (String(cm.getText()).replace(/\s/g, "") == "菲莉亞我的愛") {
            cm.warp(261000001, 1);
        } else {
            cm.sendOk("#b(什麼事都沒有發生。暗號好像不對。)#k");
        }
    }
    cm.dispose();
}
