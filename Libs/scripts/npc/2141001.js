/*
	NPC Name: 		The Forgotten Temple Manager
	Map(s): 		Deep in the Shrine - Forgotten Twilight
	Description: 		Pink Bean battle starter
*/
var status = -1;

function start() {
		if (cm.getPlayer().getLevel() < 120) {
			cm.sendOk("必須120等以上才可以挑戰#b皮卡啾#k。");
			cm.dispose();
			return;
		}
		if (cm.getPlayer().getClient().getChannel() != 1 && cm.getPlayer().getClient().getChannel() != 5) {
			cm.sendOk("皮卡啾只能在1頻或5頻挑戰。");
			cm.dispose();
			return;
		}
    var em = cm.getEventManager("PinkBeanBattle");

    if (em == null) {
	cm.sendOk("找不到腳本，請聯繫GM！！");
	cm.dispose();
	return;
    }
    var eim_status = em.getProperty("state");
	if (eim_status == null || eim_status.equals("0")) {
    var squadAvailability = cm.getSquadAvailability("PinkBean");
    if (squadAvailability == -1) {
	status = 0;
	cm.sendYesNo("你有興趣成為遠征隊隊長嗎？");

    } else if (squadAvailability == 1) {
	// -1 = Cancelled, 0 = not, 1 = true
	var type = cm.isSquadLeader("PinkBean");
	if (type == -1) {
	    cm.sendOk("由於遠征隊時間流逝，所以必須重新再申請一次遠征隊。");
	    cm.dispose();
	} else if (type == 0) {
	    var memberType = cm.isSquadMember("PinkBean");
	    if (memberType == 2) {
		cm.sendOk("你已經被列入遠征隊的黑名單了。");
		cm.dispose();
	    } else if (memberType == 1) {
		status = 5;
		cm.sendSimple("你想做什麼？ \r\n#b#L0#加入遠征隊#l \r\n#b#L1#退出遠征隊#l \r\n#b#L2#查看遠征隊名單#l");
	    } else if (memberType == -1) {
		cm.sendOk("由於遠征隊時間流逝，所以必須重新再申請一次遠征隊。");
		cm.dispose();
	    } else {
		status = 5;
		cm.sendSimple("你想做什麼？ \r\n#b#L0#加入遠征隊#l \r\n#b#L1#退出遠征隊#l \r\n#b#L2#查看遠征隊名單#l");
	    }
	} else { // Is leader
	    status = 10;
	    cm.sendSimple("你現在想做什麼？ \r\n#b#L0#查看遠征隊成員。#l \r\n#b#L1#管理遠征隊成員。#l \r\n#b#L2#編輯限制列表。#l \r\n#r#L3#進入地圖。#l");
	// TODO viewing!
	}
	    } else {
			var eim = cm.getDisconnected("PinkBeanBattle");
			if (eim == null) {
				cm.sendOk("其它遠征隊，正在對戰中。");
				cm.safeDispose();
			} else {
				cm.sendYesNo("你回來了啊。要回到戰場和遠征隊一起戰鬥嗎？");
				status = 2;
			}
	    }
	} else {
			var eim = cm.getDisconnected("PinkBeanBattle");
			if (eim == null) {
				cm.sendOk("其它遠征隊，正在對戰中。");
				cm.safeDispose();
			} else {
				cm.sendYesNo("你回來了啊。要回到戰場和遠征隊一起戰鬥嗎？");
				status = 2;
			}
	}
}

function action(mode, type, selection) {
    switch (status) {
	case 0:
	    if (mode == 1) {
			if (cm.registerSquad("PinkBean", 5, "已成為皮卡啾遠征隊長，想要參加遠征隊的玩家請開始進行申請。")) {
				cm.sendOk("你成功申請了遠征隊隊長，你必須在接下來的五分鐘召集玩家申請遠征隊，然後開始戰鬥。");
			} else {
				cm.sendOk("申請遠征隊失敗，發生了未知錯誤。");
			}
	    }
	    cm.dispose();
	    break;
	case 2:
		if (mode == 1 && !cm.reAdd("PinkBeanBattle", "PinkBean")) {
			cm.sendOk("錯誤.... 請重新再試一次。");
		}
		cm.dispose();
		break;
	case 5:
	    if (selection == 0) { // join
		var ba = cm.addMember("PinkBean", true);
		if (ba == 2) {
		    cm.sendOk("遠征隊人數已滿，請稍後再嘗試。");
		} else if (ba == 1) {
		    cm.sendOk("申請遠征隊成功。");
		} else {
		    cm.sendOk("你已經在遠征隊裡面了。");
		}
	    } else if (selection == 1) {// withdraw
		var baa = cm.addMember("PinkBean", false);
		if (baa == 1) {
		    cm.sendOk("離開遠征隊成功。");
		} else {
		    cm.sendOk("你不在遠征隊裡面。");
		}
	    } else if (selection == 2) {
		if (!cm.getSquadList("PinkBean", 0)) {
		    cm.sendOk("由於未知的錯誤，遠征隊的請求被拒絕了。");
		}
	    }
	    cm.dispose();
	    break;
	case 10:
	    if (mode == 1) {
		if (selection == 0) {
		    if (!cm.getSquadList("PinkBean", 0)) {
			cm.sendOk("由於未知的錯誤，遠征隊的請求被拒絕了。");
		    }
		    cm.dispose();
		} else if (selection == 1) {
		    status = 11;
		    if (!cm.getSquadList("PinkBean", 1)) {
			cm.sendOk("由於未知的錯誤，遠征隊的請求被拒絕了。");
			cm.dispose();
		    }
		} else if (selection == 2) {
		    status = 12;
		    if (!cm.getSquadList("PinkBean", 2)) {
			cm.sendOk("由於未知的錯誤，遠征隊的請求被拒絕了。");
			cm.dispose();
		    }
		} else if (selection == 3) { // get insode
		    if (cm.getPlayerCount(270050100) > 0) {
			cm.sendOk("其它遠征隊，正在對戰中。");
		    } else if (cm.getSquad("PinkBean") != null) {
			var dd = cm.getEventManager("PinkBeanBattle");
			dd.startInstance(cm.getSquad("PinkBean"), cm.getMap());
		    } else {
			cm.sendOk("由於未知的錯誤，遠征隊的請求被拒絕了。");
		    }
		    cm.dispose();
		}
	    } else {
		cm.dispose();
	    }
	    break;
	case 11:
	    cm.banMember("PinkBean", selection);
	    cm.dispose();
	    break;
	case 12:
	    if (selection != -1) {
		cm.acceptMember("PinkBean", selection);
	    }
	    cm.dispose();
	    break;
    }
}