/*
 * 任務 4647「訓練師的秘方」：把寵物點心 (5460000，購物商城有賣) 交給巴特斯 (1012006)，
 * 學會可以帶領多隻寵物的「寵物達人」。妖精瑪麗 (npc/1032102) 也能用進化之石教這個技能，
 * 已經學會的人不收寵物點心。
 * 沒有 startscript，接任務時伺服器也會呼叫 end，那時任務還沒開始。
 */
function start(mode, type, selection) {
    qm.dispose();
}

function end(mode, type, selection) {
    if (qm.getQuestStatus(4647) != 1) {
        qm.forceStartQuest();
        qm.dispose();
        return;
    }
    var job = qm.getJob();
    var skill = 8;
    if (job >= 1000 && job < 2000) {
        skill = 10000018;
    } else if (job == 2000 || job >= 2100 && job <= 2112) {
        skill = 20000024;
    }
    if (qm.hasSkill(skill)) {
        qm.forceCompleteQuest();
        qm.sendOk("原來你已經會帶領多隻寵物了啊！那我就沒有什麼可以教你的了。");
    } else if (qm.haveItem(5460000, 1)) {
        qm.gainItem(5460000, -1);
        qm.teachSkill(skill, 1, 1);
        qm.forceCompleteQuest();
        qm.sendOk("這就是#b#t5460000##k！好，我就把帶領多隻寵物的技能教給你。從現在起，你最多可以同時帶領 3隻寵物。");
    } else {
        qm.sendOk("想要學習帶領多隻寵物的技能，就去想辦法把#b#t5460000##k拿給我吧！到販售各種商品的購物商城應該就可以買到。");
    }
    qm.dispose();
}
