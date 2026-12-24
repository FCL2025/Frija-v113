/*
 * 任務 2217「休咪的情報」：帶著情報員名單 (4031894) 來問，問完就完成。沒有獎勵。
 * 對話依 QuestInfo 的任務說明改寫。
 */
function start(mode, type, selection) {
    qm.sendOk("你是來打聽情報的嗎？不久之前，#m103000000#的下水道開始飄出奇怪的味道。");
    qm.forceCompleteQuest();
    qm.dispose();
}

function end(mode, type, selection) {
    qm.dispose();
}
