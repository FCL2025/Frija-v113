/*
 * 地下城 : 神殿底層 (105100100) 左上方 → 隱密之地 : 崔斯坦之墓 (105100101)。
 * 完成任務 2238「紙條的主人是？」見過崔斯坦的靈魂才能進去，裡面可以接 2244「崔斯坦的繼承人」。
 */
function enter(pi) {
    if (pi.isQuestFinished(2238)) {
        pi.playPortalSE();
        pi.warp(105100101, "in00");
        return true;
    }
    pi.playerMessage(5, "有一股神秘的力量圍繞著，沒辦法進去。");
    return false;
}
