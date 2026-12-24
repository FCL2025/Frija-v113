/*
 * 任務 2325「詹姆士的下落（１）」：找到躲在城堡內的詹姆士 (1300008)。
 * 沒有 startscript，接任務時伺服器也會呼叫 end，那時任務還沒開始。
 * completeQuest 會照 Act 給 6000 經驗值並接著提示任務 2326。
 */
var status = -1;

function start(mode, type, selection) {
    qm.dispose();
}

function end(mode, type, selection) {
    if (qm.getQuestStatus(2325) != 1) {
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
        qm.sendNext("我…我怕…請一定要幫助我呀…");
    } else if (status == 1) {
        qm.sendNext("什麼？ 你是哥哥派來的麼？ 啊啊…我有救了。真是太感謝了。");
    } else {
        qm.completeQuest(2325);
        qm.dispose();
    }
}
