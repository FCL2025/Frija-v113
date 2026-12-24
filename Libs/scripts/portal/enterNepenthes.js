function enter(pi) {
    // 任務 21739「前往封印庭園的路」：巨人 9300348 沒有放在地圖上，在這裡叫出來
    if (pi.isQuestActive(21739) && pi.getQuestRecord(21739).getMobKills(9300348) == 0) {
        if (pi.getPlayerCount(920030000) > 0 || pi.getPlayerCount(920030001) > 0) {
            pi.playerMessage(5, "現在裡面有別人，請稍後再來。");
            return false;
        }
        pi.resetMap(920030001);
        pi.spawnMobOnMap(9300348, 1, 591, -60, 920030001);
        pi.warp(920030000, 0);
    } else {
        pi.warp(200060001, 0);
    }
    return true;
}
