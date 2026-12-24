/*
 * 任務 3303「卡帕萊特協會長的考驗」：把任一種寶石母礦 2 個交給仲介商 (2111007)。
 * 沒有 startscript，接任務時伺服器也會呼叫 end，那時任務還沒開始。
 * WZ 完成那一側不檢查道具，所以由玩家選要交哪一種，在這裡檢查並收走。Act 沒有獎勵。
 */
var status = -1;
var ores = [];

function start(mode, type, selection) {
    qm.dispose();
}

function end(mode, type, selection) {
    if (qm.getQuestStatus(3303) != 1) {
        qm.forceStartQuest();
        qm.dispose();
        return;
    }
    if (mode != 1) {
        qm.dispose();
        return;
    }
    status++;
    if (status == 0) {
        var text = "寶石母礦準備好了嗎？要給我哪一種呢？只要#b同一種母礦 2個#k就可以了。#b";
        for (var id = 4020000; id <= 4020008; id++) {
            if (qm.haveItem(id, 2)) {
                text += "\r\n#L" + ores.length + "##v" + id + "# #t" + id + "# 2個#l";
                ores.push(id);
            }
        }
        if (ores.length == 0) {
            qm.sendOk("還沒準備好嗎？不分種類，只要把任一種#b寶石的母礦 2個#k拿來給我，就能幫你加入卡帕萊特。");
            qm.dispose();
            return;
        }
        qm.sendSimple(text);
    } else {
        if (selection >= 0 && selection < ores.length && qm.haveItem(ores[selection], 2)) {
            qm.gainItem(ores[selection], -2);
            qm.forceCompleteQuest();
            qm.sendNext("請等一下我去拿個東西，以幫助您更容易通過卡帕萊特協會長的考驗。");
        }
        qm.dispose();
    }
}
