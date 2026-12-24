/*
 * 被封鎖的研究室 (926120100) 的鍊成陣，任務 3310「卡森的實驗」：
 * 放上魔力吸收裝置 (4031698) 後啟動，拿回失去光輝的魔力吸收裝置 (4031709)。
 */
function act() {
    if (rm.isQuestActive(3310) && !rm.haveItem(4031709, 1)) {
        if (rm.canHold(4031709, 1)) {
            rm.gainItem(4031709, 1);
        } else {
            rm.playerMessage(5, "其他欄空間不足，沒辦法拿回魔力吸收裝置。");
        }
    }
}
