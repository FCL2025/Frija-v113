/*
	NPC Name: 		Nineheart
	Description: 		Quest - Do you know the black Magician?
*/

var status = -1;

function start(mode, type, selection) {
    if (mode == 1) {
	status++;
    } else {
	if (status == 6) {
	    qm.sendNext("喔，還有不明白的地方嗎？再來找我，我會從頭再解釋一次。");
	    qm.safeDispose();
	    return;
	}
	status--;
    }
    if (status == 0) {
	qm.sendNext("嗨, #h0#. 歡迎來到 #p1101000# 騎士團。我是 #p1101002#，目前擔任年輕女皇的軍師。往後我們會常常見面，先好好認識一下吧，哈哈！");
    } else if (status == 1) {
	qm.sendNextPrev("我想你一定有很多疑問，因為一切都發生得太快了。我會一件一件向你說明，先從這裡是什麼地方、你在這裡要做什麼開始吧。");
    } else if (status == 2) {
	qm.sendNextPrev("這個島叫做耶雷弗。託女皇的魔力，這座島平常像船一樣漂浮在空中，巡視楓之谷世界。不過現在，我們因為某個原因停留在這裡。");
    } else if (status == 3) {
	qm.sendNextPrev("這位年輕的女皇是楓之谷世界的統治者。什麼？你是第一次聽說？啊，這也難怪。她雖然是楓之谷世界的統治者，卻不喜歡干涉世事，只是從遠處守望，確認一切平安。至少到目前為止都是這樣。");
    } else if (status == 4) {
	qm.sendNextPrev("但是現在的情況不同了。我們在楓之谷世界各地發現了黑魔法師即將復活的徵兆。絕對不能讓黑魔法師像過去那樣，再次讓楓之谷世界陷入恐懼！");
    } else if (status == 5) {
	qm.sendNextPrev("不過那已經是很久以前的事了，現在的人們並不知道黑魔法師有多麼可怕。大家都習慣了今天的和平，忘記了楓之谷世界曾經是多麼混亂。如果我們什麼都不做，黑魔法師將會再次統治楓之谷世界！");
    } else if (status == 6) {
	qm.askAcceptDecline("以上是我的解釋，有問題嗎？ \r\n\r\n#fUI/UIWindow.img/QuestIcon/4/0# \r\n#fUI/UIWindow.img/QuestIcon/8/0# 380 經驗值");
    } else if (status == 7) {
	if (qm.getQuestStatus(20016) == 0) {
	    qm.gainExp(380);
	    qm.forceCompleteQuest();
	}
	qm.sendNext("很高興你明白了我們目前的處境。不過以你現在的能力，別說是黑魔法師本人，就連他的爪牙都對付不了。事實上，你連他爪牙的手下都打不過。以你目前的等級，要怎麼保護楓之谷世界呢？");
    } else if (status == 8) {
	qm.sendNextPrev("雖然你已經加入了騎士團，但還不能被認可為騎士。你連修煉騎士都還不是，當然也不是正式騎士。如果一直停留在現在的等級，你只能當 #p1101000# 騎士團的雜工而已。");
    } else if (status == 9) {
	qm.sendNextPrev("不過，沒有人第一天就是強大的騎士。女皇要的不是強者，而是有勇氣、能透過嚴格修煉成長為強大騎士的人。所以你應該先成為修煉騎士，等到那時我們再談你的任務。");
    } else if (status == 10) {
	qm.sendPrev("從左邊的傳送點前往修煉之森，你會在那裡找到修煉教官 #p1102000#，他會教你如何變強。在達到 10 級之前，可別讓我看到你到處閒晃，聽到了嗎？");
	qm.safeDispose();
    }
}

function end(mode, type, selection) {
}