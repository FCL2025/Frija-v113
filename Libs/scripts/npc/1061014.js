/* Mu Young
	Boss Balrog
*/


var status = -1;
var balrogMode; // false = easy, true = hard

function action(mode, type, selection) {
    switch (status) {
	case -1:
	    status = 0;
	    switch (cm.getChannelNumber()) {
		case 5:
		    balrogMode = true;
		    cm.sendNext("目前所在的頻道可以申請#b普通巴洛古遠征隊#k。如果想參加其他模式，請移動到對應的頻道。\n\r #b#i3994116# 5 頻道 / 40 級以上 / 6 ~ 15 人 \n#b#i3994115# 其他頻道 / 40 級 ~ 70 級 / 3 ~ 6 人");
		    break;
		default:
		    balrogMode = false;
		    cm.sendNext("目前所在的頻道可以申請#b簡易巴洛古遠征隊#k。如果想參加其他模式，請移動到對應的頻道。\n\r #b#i3994116# 5 頻道 / 40 級以上 / 6 ~ 15 人 \n#b#i3994115# 其他頻道 / 40 級 ~ 70 級 / 3 ~ 6 人");
		    break;
	    }
	    break;
	case 0:
	    var em = cm.getEventManager(balrogMode ? "BossBalrog_NORMAL" : "BossBalrog_EASY");

	    if (em == null) {
		cm.sendOk("副本目前沒有開啟，請聯絡管理員。");
		cm.safeDispose();
		return;
	    }

	    if (cm.getParty() != null) {
	var prop = em.getProperty("state");
	if (prop == null || prop.equals("0")) {
		var squadAvailability = cm.getSquadAvailability("BossBalrog");
		if (squadAvailability == -1) {
		    status = 1;
		    cm.sendYesNo("現在可以申請遠征隊，你想成為巴洛古遠征隊的隊長嗎？");

		} else if (squadAvailability == 1) {
		    // -1 = Cancelled, 0 = not, 1 = true
		    var type = cm.isSquadLeader("BossBalrog");
		    if (type == -1) {
			cm.sendOk("遠征隊的申請已經結束，請重新申請。");
			cm.safeDispose();
		    } else if (type == 0) {
			var memberType = cm.isSquadMember("BossBalrog");
			if (memberType == 2) {
			    cm.sendOk("你在這個遠征隊的限制名單裡。");
			    cm.safeDispose();
			} else if (memberType == 1) {
			    status = 5;
			    cm.sendSimple("你要做什麼? \r\n#b#L0#查看遠征隊名單#l \r\n#b#L1#加入遠征隊#l \r\n#b#L2#退出遠征隊#l");
			} else if (memberType == -1) {
			    cm.sendOk("遠征隊的申請已經結束，請重新申請。");
			    cm.safeDispose();
			} else {
			    status = 5;
			    cm.sendSimple("你要做什麼? \r\n#b#L0#查看遠征隊名單#l \r\n#b#L1#加入遠征隊#l \r\n#b#L2#退出遠征隊#l");
			}
		    } else { // Is leader
			status = 10;
			cm.sendSimple("你要做什麼? \r\n#b#L0#查看遠征隊名單#l \r\n#b#L1#管理遠征隊成員#l \r\n#b#L2#編輯限制名單#l \r\n#r#L3#進入地圖#l");
		    // TODO viewing!
		    }
	    } else {
			var eim = cm.getDisconnected(balrogMode ? "BossBalrog_NORMAL" : "BossBalrog_EASY");
			if (eim == null) {
				cm.sendOk("遠征隊的挑戰已經開始了。");
				cm.safeDispose();
			} else {
				cm.sendYesNo("你回來了啊。要重新加入遠征隊繼續戰鬥嗎？");
				status = 2;
			}
	    }
	} else {
			var eim = cm.getDisconnected(balrogMode ? "BossBalrog_NORMAL" : "BossBalrog_EASY");
			if (eim == null) {
				cm.sendOk("遠征隊的挑戰已經開始了。");
				cm.safeDispose();
			} else {
				cm.sendYesNo("你回來了啊。要重新加入遠征隊繼續戰鬥嗎？");
				status = 2;
			}
	}
	    } else {
		cm.sendOk("你必須先加入隊伍。");
		cm.safeDispose();
	    }
	    break;
	case 1:
	    if (mode == 1) {
		if (!balrogMode) { // Easy Mode
		    if (checkLevel()) {
			if (cm.registerSquad("BossBalrog", 5, " 已經成為了遠征隊隊長。如果你想加入遠征隊，請在時間內和我對話申請加入。")) {
				cm.sendOk("你已經成為了遠征隊隊長。接下來的 5 分鐘，請等待隊員們的申請。");
			} else {
				cm.sendOk("發生錯誤，請再試一次。");
			}
		    } else {
			cm.sendNext("簡易模式只有 40 級 ~ 70 級的玩家可以參加。");
		    }
		} else if (!checkLevel()) {
			cm.sendNext("普通模式必須達到 40 級才能參加。");
		} else { // Normal Mode
			if (cm.registerSquad("BossBalrog", 5, " 已經成為了遠征隊隊長。如果你想加入遠征隊，請在時間內和我對話申請加入。")) {
				cm.sendOk("你已經成為了遠征隊隊長。接下來的 5 分鐘，請等待隊員們的申請。");
			} else {
				cm.sendOk("發生錯誤，請再試一次。");
			}
		}
	    } else {
		cm.sendOk("如果你想成為遠征隊隊長，再來找我吧。");
	    }
	    cm.safeDispose();
	    break;
	case 2:
		if (mode == 1 && !cm.reAdd(balrogMode ? "BossBalrog_NORMAL" : "BossBalrog_EASY", "BossBalrog")) {
			cm.sendOk("無法重新加入遠征隊，請再試一次。");
		}
		cm.dispose();
		break;
	case 5:
	    if (selection == 0) {
		if (!cm.getSquadList("BossBalrog", 0)) {
		    cm.sendOk("由於未知的錯誤，操作失敗。");
		    cm.safeDispose();
		} else {
		    cm.dispose();
		}
	    } else if (selection == 1) { // join
		if (!checkLevel()) {
		    cm.sendOk(balrogMode ? "普通模式必須達到 40 級才能參加。" : "簡易模式只有 40 級 ~ 70 級的玩家可以參加。");
		    cm.safeDispose();
		    return;
		}
		var ba = cm.addMember("BossBalrog", true);
		if (ba == 2) {
		    cm.sendOk("遠征隊員已經達到 30 名，請稍後再試。");
		    cm.safeDispose();
		} else if (ba == 1) {
		    cm.sendOk("申請加入遠征隊成功，請等候隊長指示。");
		    cm.safeDispose();
		} else {
		    cm.sendOk("你已經參加了遠征隊，請等候隊長指示。");
		    cm.safeDispose();
		}
	    } else {// withdraw
		var baa = cm.addMember("BossBalrog", false);
		if (baa == 1) {
		    cm.sendOk("成功退出遠征隊。");
		    cm.safeDispose();
		} else {
		    cm.sendOk("你沒有參加遠征隊。");
		    cm.safeDispose();
		}
	    }
	    break;
	case 10:
	    if (selection == 0) {
		if (!cm.getSquadList("BossBalrog", 0)) {
		    cm.sendOk("由於未知的錯誤，操作失敗。");
		}
		cm.safeDispose();
	    } else if (selection == 1) {
		status = 11;
		if (!cm.getSquadList("BossBalrog", 1)) {
		    cm.sendOk("由於未知的錯誤，操作失敗。");
		    cm.safeDispose();
		}
	    } else if (selection == 2) {
		status = 12;
		if (!cm.getSquadList("BossBalrog", 2)) {
		    cm.sendOk("由於未知的錯誤，操作失敗。");
		    cm.safeDispose();
		}
	    } else if (selection == 3) { // get insode
		if (cm.getSquad("BossBalrog") != null) {
		    var dd = cm.getEventManager(balrogMode ? "BossBalrog_NORMAL" : "BossBalrog_EASY");
		    dd.startInstance(cm.getSquad("BossBalrog"), cm.getMap());
		    cm.dispose();
		} else {
		    cm.sendOk("由於未知的錯誤，操作失敗。");
		    cm.safeDispose();
		}
	    }
	    break;
	case 11:
	    cm.banMember("BossBalrog", selection);
	    cm.dispose();
	    break;
	case 12:
	    if (selection != -1) {
		cm.acceptMember("BossBalrog", selection);
	    }
	    cm.dispose();
	    break;
    }
}

// 簡易模式 40 ~ 70 級，普通模式 40 級以上
function checkLevel() {
    var lvl = cm.getPlayerStat("LVL");
    return lvl >= 40 && (balrogMode || lvl <= 70);
}
