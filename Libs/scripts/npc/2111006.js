/*
 * 派溫 (261020401)。任務 3320、3353 把玩家送到過去的記憶 926120200，
 * 還沒在那裡把話聽完就離開的人，可以由這裡再進去。
 */
function start() {
    if (cm.isQuestActive(3320) || cm.isQuestActive(3353)
            || (cm.isQuestFinished(3320) && cm.getQuestStatus(3321) == 0)
            || (cm.isQuestFinished(3353) && cm.getQuestStatus(3354) == 0)) {
        cm.sendYesNo("想要再去一次思念的世界，見見#b#p2111002##k嗎？");
    } else {
        cm.sendOk("這間研究室真的很少人來呢…有空的話，常常來陪我聊天吧！");
        cm.dispose();
    }
}

function action(mode, type, selection) {
    if (mode == 1) {
        cm.warp(926120200, 0);
    }
    cm.dispose();
}
