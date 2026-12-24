/*
 * 任務 3314「生命煉成與失蹤的煉金術師」：吃下勒塞倫 (2111009) 放在桌上的藥再回來。
 * 沒有 startscript，接任務時伺服器也會呼叫 end，那時任務還沒開始。
 * 桌子 (2111015) 沒有腳本，拿不到勒塞倫藥丸 (2022198)，所以不檢查有沒有吃過藥。
 * completeQuest 會照 Act 給 12500 經驗值和隨機一種勒塞倫藥水 20 個。
 */
var status = -1;

function start(mode, type, selection) {
    qm.dispose();
}

function end(mode, type, selection) {
    if (qm.getQuestStatus(3314) != 1) {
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
        qm.sendNext("喔~你回來了！藥的效果怎麼樣？哈哈，別擔心。這個研究是以前和我的朋友，也就是#b失蹤的煉金術師#k一起進行的。感謝你幫忙，這些藥水就送給你吧。");
    } else {
        if (qm.getInventory(2).getNumFreeSlot() < 1) {
            qm.sendOk("你的消耗欄空間不足，請先空出一格再來找我。");
        } else {
            qm.completeQuest(3314);
        }
        qm.dispose();
    }
}
