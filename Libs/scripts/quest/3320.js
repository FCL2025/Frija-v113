/*
 * 任務 3320「派溫所知道的事情」：派溫把玩家送到過去的記憶 926120200，在那裡跟特力交任務 (Act.img 獎勵)。
 */
var status = -1;

function start(mode, type, selection) {
    if (mode != 1) {
        if (status == 0) {
            qm.sendNext("嗯？你是不想前往思念的世界嗎？若想要去思念的世界，請再來找我吧！");
        }
        qm.dispose();
        return;
    }
    status++;
    if (status == 0) {
        qm.askAcceptDecline("失蹤的煉金術士…？你是說之前在這裡研究的那個年輕人嗎？嗯…頭好痛…如果你想知道他是不是你要找的人，我可以送你去思念的世界，要去看看嗎？");
    } else {
        qm.forceStartQuest();
        qm.warp(926120200, 0);
        qm.dispose();
    }
}

function end(mode, type, selection) {
    qm.dispose();
}
