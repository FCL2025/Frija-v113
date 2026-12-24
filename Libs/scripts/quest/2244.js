/*
 * 任務 2244「崔斯坦的繼承人」：阻止 200 次巴洛古的復活。
 * 次數記在這個任務的 customData，由 portal/balog_end (打贏遠征隊的巴洛古後離開的傳送點) 增加。
 * Act 是空的，獎勵依 QuestInfo 的 rewardSummary：經驗值 6,800 與崔斯坦繼承人的勳章。
 */
var status = -1;
var NEED = 200;

function start(mode, type, selection) {
    qm.dispose();
}

function end(mode, type, selection) {
    // 沒有 startscript 但有 endscript：接任務時伺服器會直接呼叫 end()，這時任務還沒開始
    if (qm.getQuestStatus(2244) == 0) {
        qm.forceStartQuest("0");
        qm.dispose();
        return;
    }
    if (mode != 1) {
        qm.dispose();
        return;
    }
    status++;
    if (status == 0) {
        var count = parseInt(qm.getQuestCustomData()) || 0;
        if (count < NEED) {
            qm.sendOk("你已經阻止了巴洛古的復活 #b" + count + "#k 次。成功阻止 #b" + NEED + "#k 次之後再來找我吧。提起勇氣來，年輕的冒險家…");
            qm.dispose();
        } else {
            qm.sendNext("你成功阻止了巴洛古的復活 " + NEED + " 次。你是真正的勇士，我認定你成為我的繼承人。");
        }
    } else {
        if (!qm.canHold(1142079, 1)) {
            qm.sendOk("裝備欄空間不足，請先整理一下背包。");
        } else {
            qm.forceCompleteQuest();
            qm.gainItem(1142079, 1);
            qm.gainExp(6800);
        }
        qm.dispose();
    }
}
