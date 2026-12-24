/*
 * 魔法森林 (101000000) -> 魔法圖書館 (101000003)
 * 任務 20718「很可疑的漢斯！」還沒遇到黑影時，進入漢斯不在的圖書館 (910110000)，見 npc/1032109。
 */
function enter(pi) {
    pi.playPortalSE();
    if (pi.isQuestActive(20718) && pi.getQuestRecord(20732).getCustomData() != "1") {
        pi.warp(910110000, 0);
    } else {
        pi.warp(101000003, 8);
    }
    return true;
}
