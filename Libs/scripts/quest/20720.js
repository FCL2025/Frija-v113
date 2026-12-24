/*
 * 任務 20720「勇士之村派遣任務開始前」：這裡只接任務，回耶雷弗找那因哈特才完成（客戶端顯示 Say.img），再接 20721。
 */
var status = -1;

function start(mode, type, selection) {
    if (mode == 1) {
        status++;
    } else {
        if (status == 0) {
            qm.dispose();
            return;
        }
        status--;
    }
    if (status == 0) {
        qm.askAcceptDecline("這段時間升級還順利嗎？現在應該在#m103000000#進行組隊任務吧。 雖然升級重要，但是還是要暫時接受騎士團的任務了 。 因為有新的情報來了。");
    } else if (status == 1) {
        qm.forceStartQuest();
        qm.dispose();
    } else {
        qm.dispose();
    }
}

function end(mode, type, selection) {
    qm.dispose();
}
