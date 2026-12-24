/*
 * 任務 2238「紙條的主人是？」：與武英對話的途中被移動到 910520000 (event/BalrogQuest)，
 * 打倒小巴洛古後跟崔斯坦的靈魂交任務，獎勵由 Act.img 發放。
 */
var status = -1;

function start(mode, type, selection) {
    if (mode != 1) {
        qm.sendNext("醒來啊！");
        qm.dispose();
        return;
    }
    status++;
    if (status == 0) {
        qm.askAcceptDecline("我不知道紙條的主人是誰。");
    } else {
        var em = qm.getEventManager("BalrogQuest");
        if (em == null) {
            qm.sendOk("現在好像沒辦法進去。");
        } else {
            qm.forceStartQuest();
            em.startInstance(qm.getPlayer());
        }
        qm.dispose();
    }
}

function end(mode, type, selection) {
    qm.dispose();
}
