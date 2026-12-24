/*
 * 任務 3933「亞廷的沙影團」：在 926000000 打倒亞廷的分身 (9100013)。
 * 分身只有重置地圖才會再出現，所以一次只能進一人。沒打倒就離開的人要放棄任務再重新接。
 * 交任務沒有腳本，由 Act 給獎勵。
 */
var status = -1;

function start(mode, type, selection) {
    if (mode != 1) {
        qm.dispose();
        return;
    }
    status++;
    if (status == 0) {
        qm.askAcceptDecline("我們沙影團要對抗兇惡的王妃，需要實力堅強的團員。只要戰勝我的分身#r#o9100013##k，我就認可你。現在就要開始嗎？");
    } else {
        if (qm.getPlayerCount(926000000) > 0) {
            qm.sendOk("現在有別人正在接受測試，請稍後再來。");
        } else {
            qm.forceStartQuest();
            qm.resetMap(926000000);
            qm.warp(926000000, 0);
        }
        qm.dispose();
    }
}

function end(mode, type, selection) {
    qm.dispose();
}
