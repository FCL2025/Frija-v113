/*
 * 任務 2216「權達開的情報」：帶著情報員名單 (4031894) 來問，問完就完成。沒有獎勵。
 * 對話依 QuestInfo 的任務說明改寫。
 */
function start(mode, type, selection) {
    qm.sendOk("#o6220000#跟#o3110100#長得很像，但是塊頭比#o3110100#大，而且會使用魔法。……咦，我會講國語很奇怪嗎？");
    qm.forceCompleteQuest();
    qm.dispose();
}

function end(mode, type, selection) {
    qm.dispose();
}
