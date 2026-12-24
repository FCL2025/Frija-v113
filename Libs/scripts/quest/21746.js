/*
 * 任務 21746「武公的測試」：在 925040001 和武公的替身 9300350 對戰，出口是 portal/outSpecialSchool。
 * 替身只有重置地圖才會再出現；沒打倒就離開的人要放棄任務再重新接（Say.img 的說明也是這樣寫）。
 */
var status = -1;

function start(mode, type, selection) {
    if (mode == 1) {
        status++;
    } else {
        if (status == 1) {
            qm.dispose();
            return;
        }
        status--;
    }
    if (status == 0) {
        qm.sendNext("#o9300351#要來搶#m250000000#的封印石？……不過，我還不能相信你。");
    } else if (status == 1) {
        qm.askAcceptDecline("我要先做個簡單的測試，只要戰勝#r#o9300350##k就可以了。準備好了嗎？");
    } else if (status == 2) {
        if (qm.getPlayerCount(925040001) > 0) {
            qm.sendNext("現在有別人正在接受測試，請稍後再來。");
            qm.dispose();
            return;
        }
        qm.forceStartQuest();
        qm.resetMap(925040001);
        qm.warp(925040001, 0);
        qm.dispose();
    } else {
        qm.dispose();
    }
}

function end(mode, type, selection) {
    qm.dispose();
}
