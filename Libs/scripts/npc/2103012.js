/*
	納希民宅的櫥櫃 - 任務 3926（耍紅蠍子團）、3929（米奇里的測試）
	任務紀錄的四個數字代表四個櫥櫃，開始時是 2222，放好的改成 3。
	變成 3333 並且交出全部道具後，才能回去找 NPC 完成任務。
*/
var slot = 3;

function action(mode, type, selection) {
    if (cm.isQuestActive(3926)) {
        put(3926, 4031579, "#p2101000#");
    } else if (cm.isQuestActive(3929)) {
        put(3929, 4031580, "#p2101011#");
    }
    cm.dispose();
}

function put(quest, item, npc) {
    var record = cm.getQuestRecord(quest);
    var data = record.getCustomData();
    if (data == null || data.length != 4) {
        data = "2222";
    }
    if (data.charAt(slot) == "3") {
        cm.sendNext("這個櫥櫃已經放過#b#t" + item + "##k了。");
        return;
    }
    if (!cm.haveItem(item)) {
        cm.sendNext("沒有可以放的#b#t" + item + "##k。如果弄丟了，請放棄任務後重新接取。");
        return;
    }
    cm.gainItem(item, -1);
    data = data.substring(0, slot) + "3" + data.substring(slot + 1);
    record.setCustomData(data);
    cm.getPlayer().updateQuest(record, true);
    if (data == "3333") {
        cm.sendNext("四個櫥櫃都放好了，回去找#b" + npc + "#k吧。");
    } else {
        cm.sendNext("把#b#t" + item + "##k放進櫥櫃了。");
    }
}
