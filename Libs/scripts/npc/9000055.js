var status = 0;

function start() {
	status = -1;
	action(1, 0, 0);
}

function action(mode, type, selection) {
	if (mode != 1) {
		cm.dispose();
	} else {
		status++;
		if(status == 0){
			cm.sendNext("嗨~我是阿勒米。現在是#b楓之谷周年慶#k，您想和我一起種楓樹嗎？借助#b溫暖的太陽#k，它可以使樹變得健康！請收集從怪物那裡得到的所有溫暖的太陽...");
		} else if (status == 1) {
			cm.sendSimple("只要大家收集到足夠的溫暖的太陽，就能讓樹長大！\r\n#b#L0#我帶來了溫暖的太陽。#l#k\r\n#b#L1#請告訴我目前收集的狀況#l#k");
		} else if (status == 2) {
			if (selection == 0) {
				cm.sendGetNumber("你帶來溫暖的太陽了嗎？請把你的#b溫暖的太陽#k給我，我會讓樹開花。你願意給我多少？", cm.itemQuantity(4001246), 0, cm.itemQuantity(4001246));
			} else {
				cm.sendOk("樹的生長狀況\r\n#B" + cm.getSunshines() + "#\r\n只要收集到足夠的數量，樹就會長到最大。");
				cm.dispose();
			}
		} else if (status == 3) {
			if (selection < 0 || selection > cm.itemQuantity(4001246)) {
				selection = cm.itemQuantity(4001246);
			}
			if (selection == 0) {
				cm.sendOk("請帶一些溫暖的太陽回來。");
			} else {
				cm.addSunshines(selection);
				cm.gainItem(4001246, -selection);
				cm.sendOk("謝謝你給我溫暖的太陽!");
			}
			cm.dispose();
		}
	}
}