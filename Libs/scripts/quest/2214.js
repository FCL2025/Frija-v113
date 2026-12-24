/*
 * 任務 2214「沼地 小屋」：在沼地小屋 (107000301) 的垃圾桶 (1052108) 找出情報員名單 (4031894)。
 * 沒有 startscript，接任務時伺服器也會呼叫 end，那時任務還沒開始。
 * 對話說只有下午 5 點到 8 點能拿到名單，這裡刻意不限制時間。
 * completeQuest 會照 Act 給名單。
 */
var status = -1;

function start(mode, type, selection) {
    qm.dispose();
}

function end(mode, type, selection) {
    if (qm.getQuestStatus(2214) != 1) {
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
        qm.sendNext("#b（將手放進落滿灰塵的垃圾桶裡，似乎摸到了什麼東西， 究竟會掏出什麼呢？）#k");
    } else {
        if (qm.getInventory(4).getNumFreeSlot() < 1) {
            qm.sendOk("你的其他欄空間不足，請先空出一格。");
        } else {
            qm.completeQuest(2214);
            if (qm.isQuestFinished(2214)) {
                qm.sendOk("#b（掏出了被蜘蛛網覆蓋的折疊的紙條。）#k");
            }
        }
        qm.dispose();
    }
}
