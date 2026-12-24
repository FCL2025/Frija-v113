function enter(pi) {
    // 任務 21733：打倒傀儡師之前，資料商店裡的是假的特魯。
    // 記錄 21762 是 1 代表傀儡師出現過，見 npc/1204005
    if (pi.isQuestActive(21733) && pi.getQuestRecord(21762).getCustomData() != "2") {
        if (pi.getQuestRecord(21762).getCustomData() == "1" && pi.getMonsterCount(910400000) == 0) {
            pi.forceStartQuest(21762, "2");
        } else {
            pi.playPortalSE();
            pi.warp(910400000, 1);
            return true;
        }
    }
    pi.playPortalSE();
    pi.warp(104000004, 1);
    return true;
}
