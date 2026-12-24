/*
 * 任務 3514「解凍感情的魔祭司」：向魔法提煉師 (2140002) 買藥 (2022337)，喝下後再回來。
 * 沒有 startscript，接任務時伺服器先照 Act 收 100 萬楓幣並給藥，接著也會呼叫 end，
 * 那時任務還沒開始。交任務時 WZ 要求身上沒有藥（count 0），伺服器在呼叫 end 前就檢查。
 * 藥會扣掉 100% 的 HP 和 MP，伺服器在 HP 或 MP 不滿時不讓它生效，所以先提醒玩家補滿。
 * completeQuest 會照 Act 給 891500 經驗值。
 */
var status = -1;

function start(mode, type, selection) {
    qm.dispose();
}

function end(mode, type, selection) {
    if (qm.getQuestStatus(3514) != 1) {
        qm.forceStartQuest();
        qm.sendOk("喝下#b#t2022337##k之後再回來找我。這藥要在#rHP和MP全滿#k的時候喝才有效，喝下後會失去所有的體力和魔力，別忘了先做好準備。");
        qm.dispose();
        return;
    }
    if (mode != 1) {
        qm.dispose();
        return;
    }
    status++;
    if (status == 0) {
        qm.sendNext("喔，你把藥喝下去了？看你的樣子，副作用果然不小…不過冰封的感情應該已經融化了吧？我的藥絕對好用！現在去穿越悔恨之路吧。");
    } else {
        if (qm.haveItem(2022337, 1)) {
            qm.sendOk("你要吃藥嗎？再好的藥不吃也是白搭。當然，吃不吃隨你的便。");
        } else {
            qm.completeQuest(3514);
        }
        qm.dispose();
    }
}
