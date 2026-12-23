/*
	轉蛋機：所有在管理面板「轉蛋機」頁啟用的機台，點 NPC 都會執行這支腳本。
	這個檔案的資料夾和檔名是固定的，不要改名。

	獎品、機率、轉蛋券和等級限制都在面板設定，這裡只有對話。抽獎、扣券和檢查背包由伺服器處理：
	每抽一次才扣一次轉蛋券，背包放不下時會先停下來，不會白白扣券。
*/
var PER_PAGE = 30; // 獎品清單一頁幾個

var machine = null;
var next = null;

function start() {
	machine = cm.getGachapon();
	if (machine == null) { // 不是從轉蛋機開啟，或剛剛被關閉
		cm.sendOk("這台轉蛋機目前沒有開放。");
		cm.dispose();
		return;
	}
	showMain();
}

function action(mode, type, selection) {
	// 對話開著的時候，機台可能已經在面板改過
	machine = cm.getGachapon();
	if (mode != 1 || machine == null) {
		cm.dispose();
		return;
	}
	next(selection);
}

function tickets() {
	return Math.floor(cm.itemQuantity(machine.ticket()) / machine.ticketCount());
}

function maxTimes() {
	return Math.min(50, tickets());
}

function options() {
	var max = maxTimes();
	var text = "";
	if (max >= 1) {
		text += "#L1#轉 1 次#l\r\n";
	}
	if (max >= 10) {
		text += "#L10#轉 10 次#l\r\n";
	}
	if (max >= 2) {
		text += "#L100#自己決定次數（最多 " + max + " 次）#l\r\n";
	}
	return text;
}

function showMain() {
	var ticket = machine.ticket();
	var text = "#e" + machine.name() + "#n\r\n\r\n"
		+ "#i" + ticket + "# #b#t" + ticket + "##k：你有 #r" + cm.itemQuantity(ticket) + "#k 張，每次使用 "
		+ machine.ticketCount() + " 張\r\n";
	var problem = cm.gachaponProblem();
	if (problem != null) {
		text += "\r\n#r" + problem + "#k\r\n#b";
	} else {
		text += "\r\n#b" + options();
	}
	if (machine.prizes().size() > 0) {
		text += "#L200#查看獎品與機率#l\r\n";
	}
	next = choose;
	cm.sendSimple(text + "#k#L999#離開#l");
}

function choose(selection) {
	if (selection == 1 || selection == 10) {
		spin(selection);
	} else if (selection == 100 && maxTimes() >= 2) {
		next = spin;
		cm.sendGetNumber("你要轉幾次？", maxTimes(), 1, maxTimes());
	} else if (selection == 200) {
		showPrizes(0);
	} else if (selection == 300) {
		showMain();
	} else {
		cm.dispose();
	}
}

function spin(times) {
	var result = cm.spinGachapon(times);
	var text = "";
	if (result.done() > 0) {
		text += "#e轉了 " + result.done() + " 次，恭喜你獲得：#n\r\n\r\n";
		var prizes = result.prizes();
		for (var i = 0; i < prizes.length; i++) {
			var total = prizes[i].quantity() * result.count(prizes[i]);
			text += "#i" + prizes[i].itemId() + "# " + (prizes[i].announce() ? "#r" : "#b") + "#t" + prizes[i].itemId() + "##k"
				+ (total > 1 ? " x " + total : "") + "\r\n";
		}
	}
	if (result.problem() != null) {
		text += "\r\n#r" + result.problem() + "#k\r\n";
	}
	text += "\r\n還有 #r" + cm.itemQuantity(machine.ticket()) + "#k 張 #t" + machine.ticket() + "#\r\n#b";
	if (result.problem() == null) {
		text += options();
	}
	next = choose;
	cm.sendSimple(text + "#L300#回上一頁#l\r\n#k#L999#離開#l");
}

function percent(value) {
	return (value >= 1 ? value.toFixed(1) : value >= 0.01 ? value.toFixed(2) : value.toFixed(4)) + "%";
}

function showPrizes(page) {
	var prizes = machine.byChance(); // 最稀有的在前面
	var pages = Math.ceil(prizes.length / PER_PAGE);
	page = Math.max(0, Math.min(page, pages - 1));
	var text = "#e" + machine.name() + "#n 的獎品（" + prizes.length + " 種，第 " + (page + 1) + " / " + pages + " 頁）\r\n\r\n";
	for (var i = page * PER_PAGE; i < Math.min((page + 1) * PER_PAGE, prizes.length); i++) {
		text += (prizes[i].announce() ? "#r" : "#b") + "#t" + prizes[i].itemId() + "##k"
			+ (prizes[i].quantity() > 1 ? " x " + prizes[i].quantity() : "") + "　" + percent(machine.percent(prizes[i])) + "\r\n";
	}
	text += "\r\n#b";
	if (page + 1 < pages) {
		text += "#L" + (page + 1) + "#下一頁#l\r\n";
	}
	if (page > 0) {
		text += "#L" + (page - 1) + "#上一頁#l\r\n";
	}
	next = turnPage;
	cm.sendSimple(text + "#k#L999#回到轉蛋機#l");
}

function turnPage(selection) {
	if (selection == 999) {
		showMain();
	} else {
		showPrizes(selection);
	}
}
