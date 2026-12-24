/*
 * 任務 2245「前往崔斯坦的墳墓」：2238 進行中、沒有打倒小巴洛古就離開的人，可以再進去一次。
 * interval 是 0，所以進場時就完成，下次才能再接。沒有 Act 獎勵。
 */
var status = -1;

function start(mode, type, selection) {
    if (mode != 1) {
        qm.dispose();
        return;
    }
    status++;
    if (status == 0) {
        qm.askAcceptDecline("在崔斯坦的墳墓中沒有消滅巴洛古。想再去試試看嗎？");
    } else {
        var em = qm.getEventManager("BalrogQuest");
        if (em == null) {
            qm.sendOk("現在好像沒辦法進去。");
        } else {
            qm.forceCompleteQuest();
            em.startInstance(qm.getPlayer());
        }
        qm.dispose();
    }
}

function end(mode, type, selection) {
    qm.dispose();
}
