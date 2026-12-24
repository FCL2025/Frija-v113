/*
 * 任務 1051「弓箭手轉職」：在 1048 選了弓箭手的初心者，由楓之谷GM送到可以轉職的 100000000。
 * 沒有 Act 獎勵，傳送後任務就完成。
 */
var status = -1;

function start(mode, type, selection) {
    // 伺服器不檢查 infoex
    if (mode != 1 || qm.getQuestRecord(7631).getCustomData() != "300") {
        qm.dispose();
        return;
    }
    status++;
    if (status == 0) {
        qm.sendNext("你很適合當弓箭手，現在的等級已經可以轉職了！");
    } else if (status == 1) {
        qm.askAcceptDecline("要轉職為弓箭手嗎？我可以直接送你到#b#m100000000##k。");
    } else if (status == 2) {
        if (qm.getPlayer().getEventInstance() != null) {
            qm.sendOk("你現在好像在忙，等你離開這裡再說吧。");
        } else {
            qm.forceCompleteQuest();
            qm.warp(100000000, 0);
        }
        qm.dispose();
    } else {
        qm.dispose();
    }
}

function end(mode, type, selection) {
    qm.dispose();
}
