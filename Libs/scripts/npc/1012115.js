/*
 * 肥肥農場的黑影，任務 20706「肥肥農場的黑影」。
 * 記錄 20731 變成 1 就能回去找 1103001 交任務，經驗值由 Act.img 給。
 * 客戶端比對的是一般任務記錄 (infoNumber)，要用 forceStartQuest(編號, 值)，不能用 updateInfoQuest。
 */
function start() {
    if (cm.isQuestActive(20706)) {
        cm.forceStartQuest(20731, "1");
        cm.sendOk("你發現了黑影！趕快回去告訴#b#p1103001##k吧。");
    } else if (cm.isQuestFinished(20706)) {
        cm.sendOk("黑影已經消失了。");
    } else {
        cm.sendOk("這裡看起來好像有什麼可疑的地方。");
    }
    cm.dispose();
}
