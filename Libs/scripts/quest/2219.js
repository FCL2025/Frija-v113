/*
 * 任務 2219「地鐵站服務員的情報」：帶著情報員名單 (4031894) 來問，問完就完成。沒有獎勵。
 * 對話依 QuestInfo 的任務說明改寫。
 */
function start(mode, type, selection) {
    qm.sendOk("說到#o9300003#啊，牠本來沒有那麼大，聽說是#o210100#喝了#b成長魔法藥#k才變大的……");
    qm.forceCompleteQuest();
    qm.dispose();
}

function end(mode, type, selection) {
    qm.dispose();
}
