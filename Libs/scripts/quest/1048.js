/*
 * 任務 1048「推薦職業」：楓之谷GM推薦職業。
 * 選好的職業記在 7631 (1049~1053 的 infoNumber)，客戶端看到對應的數字才會開始那個職業的轉職任務。
 */
var status = -1;
var jobs = ["戰士", "法師", "弓箭手", "盜賊", "海盜"];

function start(mode, type, selection) {
    if (mode != 1) {
        qm.dispose();
        return;
    }
    status++;
    if (status == 0) {
        qm.sendNext("是位新的旅行者吧？還很陌生吧？我是#p9010000#，好好聽著，人物的各項屬性都關係著以後的冒險經歷，所以選擇適合自己的職業是很重要的。");
    } else if (status == 1) {
        var text = "法師要達到 8 級，其他職業要達到 10 級才能轉職。你對哪一種職業有興趣呢？#b";
        for (var i = 0; i < jobs.length; i++) {
            text += "\r\n#L" + i + "#" + jobs[i] + "#l";
        }
        qm.sendSimple(text + "\r\n#L5#我想自己決定#l#k");
    } else if (status == 2) {
        if (selection >= 0 && selection < jobs.length) {
            qm.forceStartQuest(7631, String((selection + 1) * 100));
            qm.sendOk("#b" + jobs[selection] + "#k嗎？我也覺得很適合你！等你的等級足夠，我就送你去可以轉職的地方。");
        } else {
            qm.sendOk("自己決定也很好。祝你旅途愉快！");
        }
        qm.forceCompleteQuest();
        qm.dispose();
    } else {
        qm.dispose();
    }
}

function end(mode, type, selection) {
    qm.dispose();
}
