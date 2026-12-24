/* Author: Xterminator
	NPC Name: 		Trainer Bartos
	Map(s): 		Victoria Road : Pet-Walking Road (100000202)
	Description: 		Pet Trainer
*/
var status = 0;

function start() {
    status = -1;
    action(1, 0, 0);
}

function action(mode, type, selection) {
    if (status == 0 && mode == 0) {
	cm.dispose();
	return;
    } else if (status >= 1 && mode == 0) {
	cm.sendNext("需要的時候可以來找我。");
	cm.dispose();
	return;
    }
    if (mode == 1)
	status++;
    else
	status--;
    if (status == 0) {
	cm.sendSimple("你想要跟我談什麼？？\r\n#L0##b我想要訓練寵物。#l\r\n#L1#我想要學習帶領多隻寵物的技能。#k#l");
    } else if (status == 1) {
	if (selection == 0) {
	    if (cm.haveItem(4031035)) {
		cm.sendNext("信已經交給你了。帶著寵物越過這些障礙，把信交給上面的 #b#p1012007##k，他會幫你提高和寵物之間的親密度。");
		cm.dispose();
	    } else {
		cm.sendYesNo("這裡是和寵物一起散步的路。你可以只是隨意走走，也可以帶著寵物越過這裡的障礙來訓練牠。如果和寵物還不夠親近，牠可能不太會聽你的話... 怎麼樣？想訓練你的寵物嗎？");
	    }
	} else {
	    cm.sendOk("想同時帶領多隻寵物嗎？先#b把寵物召喚出來#k，再接下我的任務#b「證明身為訓練師的能力」#k。找到我藏起來的紙條，再帶一個#b#t5460000##k給我，我就教你。\r\n\r\n不想解任務的話，#b#m101000200##k的#b#p1032102##k也能教你，不過要收#b#t5380000# 5個#k。");
	    cm.dispose();
	}
    } else if (status == 2) {
	if (!cm.canHold(4031035)) {
	    cm.sendOk("你的其他欄空間不足，請先空出一格再來找我。");
	    cm.dispose();
	    return;
	}
	cm.gainItem(4031035, 1);
	cm.sendNext("這是要交給 #b#p1012007##k 的信。帶著寵物越過障礙，把信交給他吧。祝你好運！");
	cm.dispose();
    }
}