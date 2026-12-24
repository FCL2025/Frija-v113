/*
 * 黑魔法師的研究室 (261040000) 的魔法陣 (2111020、2111021、2111022 三個檔案內容相同)，
 * 任務 3345「暗黑巫師的魔法陣」：依 上 → 左 → 右 的順序發動，順序錯了要從頭開始。
 * 進度記在任務的記錄，由 2111023 (中央) 完成。
 */
function start() {
    if (cm.isQuestActive(3345)) {
        var step = parseInt(cm.getQuestRecord(3345).getCustomData()) || 0;
        if (step < 4) {
            if (step == cm.getNpc() - 2111020) {
                cm.forceStartQuest(3345, String(step + 1));
                cm.sendOk("#b(魔法陣發動了。)#k");
            } else {
                cm.forceStartQuest(3345, "0");
                cm.sendOk("#b(魔法陣的光芒全部消失了。看來發動的順序不對。)#k");
            }
        }
    }
    cm.dispose();
}
