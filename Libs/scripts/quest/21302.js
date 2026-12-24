/*
 * 狂狼勇士三轉，任務 21302「製作紅珠玉」：把紅珠玉 (4032312) 交給瑪哈 (1201002) 就三轉。
 * 紅珠玉來自鏡子洞窟的 aran3rd2 事件（portal/enterMCave.js），或用強化合成技術製作。
 *
 * 這個任務沒有 startscript，伺服器在接下任務時也會呼叫 end，那時任務還沒開始。
 * WZ 只檢查 NPC，所以職業和前一個任務 21301 由這裡檢查。
 */
var status = -1;

function start(mode, type, selection) {
    qm.dispose();
}

function end(mode, type, selection) {
    if (qm.getQuestStatus(21302) != 1) {
        if (qm.getJob() != 2110) {
            qm.sendOk("只有完成二轉、還沒三轉的狂狼勇士才能接下這個任務。");
        } else if (qm.getQuestStatus(21301) != 2) {
            qm.sendOk("請先完成#p1201002#的任務「捉拿小偷！」，再來製作#b#t4032312##k。");
        } else {
            qm.forceStartQuest();
        }
        qm.dispose();
        return;
    }
    if (mode != 1) {
        if (status == 1) {
            qm.sendNext("等你想好再來找我。");
        }
        qm.dispose();
        return;
    }
    status++;
    if (status == 0) {
        qm.sendNext("啊！ 這，這個...想起製作 紅珠玉 的方法了嗎？啊啊...就算你腦袋尚未解凍又兼健忘症的人，我也無法棄你於不顧...啊！我怎麼又來了！快點將寶石交出來！");
    } else if (status == 1) {
        qm.askAcceptDecline("很好， 紅珠玉的力量也恢復了，再將你的力量喚醒一些。你的等級已經比之前上升許多，應該能喚醒更多力量！");
    } else {
        if (qm.getJob() != 2110) {
            qm.sendOk("只有完成二轉、還沒三轉的狂狼勇士才能喚醒這份力量。");
        } else if (!qm.haveItem(4032312, 1)) {
            qm.sendOk("#b#t4032312##k呢？你身上沒有啊！快去把它找來！");
        } else if (qm.getPlayerStat("RSP") > (qm.getPlayerStat("LVL") - 70) * 3) {
            qm.sendOk("你還有二轉的技能點數沒有用完，先把技能點數用完再來找我。");
        } else {
            qm.gainItem(4032312, -1);
            qm.forceCompleteQuest();
            qm.changeJob(2111);
            qm.worldMessage("『轉職快報』：恭喜玩家." + qm.getChar().getName() + "  成功狂狼勇士三轉讓我們熱烈的祝福他/她吧！");
            qm.sendOk("快點將之前的能力找回來。像以前一樣一起去冒險...");
        }
        qm.dispose();
    }
}
