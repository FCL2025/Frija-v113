var status = -1;

function start(mode, type, selection) {
    qm.dispose();
}

function end(mode, type, selection) {
    // 這個任務沒有 startscript，伺服器在特魯那裡接下任務時也會呼叫 end，這時任務還沒開始。
    if (qm.getQuestStatus(21720) == 0) {
	qm.forceStartQuest();
	qm.dispose();
	return;
    }
    if (mode == 1) {
	status++;
    } else {
	if (status == 6) {
	    qm.dispose();
	    return;
	}
	status--;
    }
    if (status == 0) {
	qm.sendNextS("有什麼事嗎？#p1002104#傳消息來說，你在維多利亞島一邊幫他工作，一邊努力修煉。怎麼了？什麼？黑色翅膀？", 8);
    } else if (status == 1) {
	qm.sendNextPrevS("#b(告訴她傀儡師和黑色翅膀的事，以及他們的目的。)#k", 2);
    } else if (status == 2) {
	qm.sendNextPrevS("原來如此…我都不知道有黑色翅膀這樣的組織…明知道黑魔法師有多危險，還想讓他復活，真是一群笨蛋。", 8);
    } else if (status == 3) {
	qm.sendNextPrevS("說…說得也是…\r\n#b(她說話還真是直接。)#k", 2);
    } else if (status == 4) {
	qm.sendNextPrevS("預言書上說，英雄將會復活，與黑魔法師戰鬥。我本來不確定是不是真的，不過這樣一來就能肯定，黑魔法師還存在於這個世界上。", 8);
    } else if (status == 5) {
	qm.sendNextPrevS("妳不害怕嗎？", 2);
    } else if (status == 6) {
	qm.sendYesNo("害怕？哼，黑魔法師出現又怎麼樣，不是有你會保護我們嗎？反而讓我更想幫你為那場大戰做好準備。啊，說到這個，我找到了一個#b技能#k，你要看看嗎？");
    } else if (status == 7) {
	if (qm.getQuestStatus(21720) == 1) {
	    qm.forceCompleteQuest();
	    qm.teachSkill(21001003, qm.getPlayer().getLearnedSkillLevel(21001003), 20);
	    qm.gainExp(3900);
	}
	qm.aranTutInstructionalBubble("Effect/BasicEff.img/AranGetSkill");
	qm.sendNextS('#b(想起了神速之矛技能！)#k', 2);
    } else if (status == 8) {
	qm.sendNextPrevS("這個技能是我在解讀古老的史書時發現的。我猜可能是你過去用過的技能，看來我猜對了。雖然你還沒有以前那麼強，不過總有一天會恢復的。", 8);
    } else if (status == 9) {
	qm.sendNextPrevS("你正在一步一步變強，我也會一直在這裡替你加油。沒有什麼好怕的，你不會輸的。你從冰裡醒過來，可不是為了輸給黑魔法師吧？這一次一定要徹底打敗他！", 8);
    } else if (status == 10) {
	qm.sendPrevS("為了做到這一點，你能做的只有一件事，就是修煉、修煉、再修煉。回維多利亞島繼續修煉吧，要變得強到讓黑魔法師毫無勝算！", 8);
    } else if (status == 11) {
	qm.dispose();
    }
}