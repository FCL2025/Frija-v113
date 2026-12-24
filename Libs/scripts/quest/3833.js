/*
 * 任務 3833「尋找不夠的藥材」：在能力範圍內多找百年人蔘 (4000294) 給裘老頭 (2092000)。
 * 沒有 startscript，接任務時伺服器也會呼叫 end，那時任務還沒開始。
 * Act 是空的，獎勵由原廠腳本依數量決定，這裡照其他 OdinMS 系伺服器的同一支腳本。
 */
var status = -1;
var tier = null;
// 收下的數量、經驗值、獎勵道具 [代碼, 數量]
var tiers = [
    [1000, 54000, [[2040501, 1], [2000005, 50]]],
    [600, 54000, [[2020013, 50]]],
    [500, 54000, []],
    [100, 45000, []],
    [50, 10000, [[2020007, 50]]],
    [1, 10, [[2000000, 1]]]
];

function start(mode, type, selection) {
    qm.dispose();
}

function end(mode, type, selection) {
    if (qm.getQuestStatus(3833) != 1) {
        qm.forceStartQuest();
        qm.dispose();
        return;
    }
    if (mode != 1) {
        if (status == 0) {
            qm.sendOk("數量越多越好，那就再多找一些#b#t4000294##k來吧。");
        }
        qm.dispose();
        return;
    }
    status++;
    if (status == 0) {
        for (var i = 0; i < tiers.length && tier == null; i++) {
            if (qm.haveItem(4000294, tiers[i][0])) {
                tier = tiers[i];
            }
        }
        if (tier == null) {
            qm.sendOk("還沒找到#b#t4000294##k嗎？在你的能力範圍之內多找一些來吧。");
            qm.dispose();
            return;
        }
        qm.sendYesNo("你帶來了#b#t4000294# " + qm.itemQuantity(4000294) + "個#k啊！我會收下其中的#b" + tier[0] + "個#k，帶來的越多，謝禮也越好。現在就交給我嗎？");
    } else {
        if (!qm.haveItem(4000294, tier[0])) {
            qm.sendOk("#b#t4000294##k的數量不夠啊。");
        } else if (qm.getInventory(2).getNumFreeSlot() < tier[2].length) {
            qm.sendOk("你的消耗欄空間不足，請先空出" + tier[2].length + "格再來找我。");
        } else {
            qm.gainItem(4000294, -tier[0]);
            for (var j = 0; j < tier[2].length; j++) {
                qm.gainItem(tier[2][j][0], tier[2][j][1]);
            }
            qm.gainExp(tier[1]);
            qm.forceCompleteQuest();
            qm.sendOk("呵呵... 真是好心的冒險家呀。有了這些藥材就不用擔心了，這是我的一點謝意。");
        }
        qm.dispose();
    }
}
