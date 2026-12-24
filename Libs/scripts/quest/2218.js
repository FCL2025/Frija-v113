/*
 * 任務 2218「內拉的情報」：帶著情報員名單 (4031894) 來問，問完就完成。沒有獎勵。
 * 對話依 QuestInfo 的任務說明改寫。
 */
function start(mode, type, selection) {
    qm.sendOk("#m103000000#的魔法師#b#p9020000##k最近的表情非常不安……會不會跟什麼陰謀有關呢？");
    qm.forceCompleteQuest();
    qm.dispose();
}

function end(mode, type, selection) {
    qm.dispose();
}
