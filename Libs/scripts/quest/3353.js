/*
 * 任務 3353「特力的願望」：進入 261020401 時自動開始，派溫再次把玩家送到過去的記憶 926120200，
 * 在那裡跟特力交任務 (Act.img 獎勵)。
 */
var status = -1;

function start(mode, type, selection) {
    if (mode != 1) {
        qm.dispose();
        return;
    }
    status++;
    if (status == 0) {
        qm.sendNext("喔喔，你又來啦！好久沒有人來陪我聊天了…嗯？你想再聽聽上次看到的#b#p2111002##k的事情？");
    } else if (status == 1) {
        qm.askAcceptDecline("原來你還惦記著他啊！好，那我就再送你去一次思念的世界。準備好了嗎？");
    } else {
        qm.forceStartQuest();
        qm.warp(926120200, 0);
        qm.dispose();
    }
}

function end(mode, type, selection) {
    qm.dispose();
}
