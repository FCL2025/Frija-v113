/**
-- Odin JavaScript --------------------------------------------------------------------------------
	A Pile of Herbs - The Forest of Patience <Step 5> (101000104)
-- By ---------------------------------------------------------------------------------------------
	Information
-- Version Info -----------------------------------------------------------------------------------
	1.0 - First Version by Information
---------------------------------------------------------------------------------------------------
*/

function start() {
    status = -1;
    action(1, 0, 0);
}

function action(mode, type, selection) {
    if (status >= 2 && mode == 0) {
	cm.sendOk("好吧，下次見。");
	cm.dispose();
	return;
    }
    if (mode == 1) {
	status++;
    }
    else {
	status--;
    }
    if (status == 0) {
	if (cm.getQuestStatus(2051) == 1 && !cm.haveItem(4031032)) {
	    if (!cm.canHold(4031032)) {
		cm.sendOk("你的其他欄空間不足，請先空出一格再來找我。");
		cm.dispose();
		return;
	    }
	    cm.gainItem(4031032, 1); // Double-Rooted Red Ginseng
	} else {
	    if (!cm.canHold(1032013) || !cm.canHold(4020007)) {
		cm.sendOk("請先把裝備欄和其他欄各空出一格再來拿吧。");
		cm.dispose();
		return;
	    }
	    var rand = 1 + Math.floor(Math.random() * 4);
	    if (rand == 1) {
		cm.gainItem(4020007, 2); // Diamond Ore
	    } else if (rand == 2) {
		cm.gainItem(4020008, 2); // Black Crystal Ore
	    } else if (rand == 3) {
		cm.gainItem(4010006, 2); // Gold Ore
	    } else if (rand == 4) {
		cm.gainItem(1032013, 1); // Red-Hearted Earrings
	    }
	}
	cm.warp(101000000, 0);
	cm.dispose();
    }
}	

