/*
 * 任務 2156「可以許願的彩虹蝸牛殼」：把紅寶王掉的 2210006 交給皮亞 (1012102)。
 * 沒有 startscript，接任務時伺服器也會呼叫 end，那時任務還沒開始。
 * WZ 完成那一側不檢查道具，Act 也是空的，所以檢查、收道具和獎勵都在這裡。
 */
function start(mode, type, selection) {
    qm.dispose();
}

function end(mode, type, selection) {
    if (qm.getQuestStatus(2156) != 1) {
        qm.forceStartQuest();
        qm.dispose();
        return;
    }
    if (qm.haveItem(2210006, 1)) {
        qm.gainItem(2210006, -1);
        qm.forceCompleteQuest();
        qm.gainExp(7500);
        qm.getPlayer().addFame(3);
        qm.getPlayer().updateSingleStat(Packages.client.MapleStat.FAME, qm.getPlayer().getFame());
        qm.sendNext("這就是#b#t2210006##k！謝謝你！咦…？原來它不是幫人實現願望，而是讓人變成蝸牛的樣子啊！\r\n\r\n#r經驗值 7500、名聲 3#k");
    } else {
        qm.sendNext("還沒拿到#b#t2210006##k嗎？去海岸草叢區域打倒#r#o2220000##k就能得到了！");
    }
    qm.dispose();
}
