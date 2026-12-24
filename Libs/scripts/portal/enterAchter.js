function enter(pi) {
    // 任務 21754：打倒變身術師之前，弓箭手培訓中心裡的是假的赫麗娜。
    // 記錄 21765 是 1 代表變身術師出現過，見 npc/1204032
    if (pi.isQuestFinished(21753) && pi.getQuestStatus(21754) == 0 && pi.getQuestRecord(21765).getCustomData() != "2") {
        if (pi.getQuestRecord(21765).getCustomData() == "1" && pi.getMonsterCount(910050000) == 0) {
            pi.forceStartQuest(21765, "2");
        } else {
            pi.playPortalSE();
            pi.warp(910050000, 1);
            return true;
        }
    }
    pi.playPortalSE();
    pi.warp(100000201, 0);
    return true;
}
