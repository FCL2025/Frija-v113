function enter(pi) {
    // 任務 21751 完成後第一次進圖書館：封印石已經被紳士拿走，記錄 21764 改成 1 才能接任務 21753
    if (pi.isQuestFinished(21751) && pi.getQuestStatus(21753) == 0 && pi.getQuestRecord(21764).getCustomData() != "1") {
        pi.forceStartQuest(21764, "1");
        pi.spawnMobOnMap(9300353, 1, -50, 190, 300000011);
        pi.playerMessage(5, "黑色翅膀的紳士搶先一步拿走了封印石！");
    }
    pi.playPortalSE();
    pi.warp(300000011, 0);
    return true;
}
