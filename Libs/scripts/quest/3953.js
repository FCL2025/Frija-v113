/*
 * 任務 3953「說服莫哈默德」：送他喜歡的鋰 (4011008)，他自己 (npc/2100001) 就能冶煉。
 * 沒有 startscript，接任務時伺服器也會呼叫 end，那時任務還沒開始。
 * Act 沒有獎勵；下一個任務 3954 向 2101010 接。
 */
function start(mode, type, selection) {
    qm.dispose();
}

function end(mode, type, selection) {
    if (qm.getQuestStatus(3953) != 1) {
        qm.forceStartQuest();
        qm.dispose();
        return;
    }
    if (qm.haveItem(4011008, 1)) {
        qm.gainItem(4011008, -1);
        qm.forceCompleteQuest();
        qm.sendNext("喔…！這不是#b#t4011008##k嗎？你還滿懂禮貌的嘛。好吧，#o3220001#的事我就不再多說什麼了。去告訴#b#p2101010##k吧。");
    } else {
        qm.sendNext("貌似沒有我想要的東西呢。");
    }
    qm.dispose();
}
