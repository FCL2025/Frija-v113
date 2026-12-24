var returnmap = 240050400;

function init() {
    // 0 = Not started, 1 = started, 2 = first head defeated, 3 = second head defeated
    em.setProperty("state", "0");
    em.setProperty("leader", "true");
    em.setProperty("preheadCheck", "0");
}

function setup(eim, leaderid) {
    em.setProperty("state", "1");
    em.setProperty("preheadCheck", "0");
    em.setProperty("leader", "true");

    var eim = em.newInstance("HorntailBattle");
    eim.setInstanceMap(240060000).resetFully();
    eim.setInstanceMap(240060100).resetFully();
    eim.setInstanceMap(240060200).resetFully();
    eim.startEventTimer(60 * 1000 * 720); //now changed to 2 hours
    eim.schedule("CheckHorntailHead", 3000);
    return eim;
}
function CheckHorntailHead(eim) {
    var prop = em.getProperty("preheadCheck");
    if (prop.equals("0")) {
        eim.schedule("CheckHorntailHead", 3000);
    } else if (prop.equals("1")) {
        em.setProperty("preheadCheck", "2");
        var mob = em.getMonster(8810024); // First HT Head
        eim.registerMonster(mob);
        eim.getMapFactory().getMap(240060000).spawnMonsterOnGroundBelow(mob, new java.awt.Point(890, 230));
        eim.broadcastPlayerMsg(5, "闇黑龍王吼了一聲，你必須殺死闇黑龍王的左頭顱，才能進入下一關。");
        eim.schedule("CheckHorntailHead", 3000);
		em.setProperty("state", "2");
    } else if (prop.equals("2")) {
        eim.schedule("CheckHorntailHead", 3000);
    } else if (prop.equals("3")) {
        em.setProperty("preheadCheck", "4");
        var mob = em.getMonster(8810025); // Second HT Head
        eim.registerMonster(mob);
        eim.getMapFactory().getMap(240060100).spawnMonsterOnGroundBelow(mob, new java.awt.Point( - 360, 230));
        eim.broadcastPlayerMsg(5, "闇黑龍王吼了一聲，你必須殺死闇黑龍王的右頭顱，才能進入下一關。");
    }
}
// 前兩關（240060000、240060100）全滅、斷線或時間到時，伺服器不會清掉遠征隊
// （MapleMap.getSquadByMap 只認得 240060200），隊伍會一直停在「戰鬥中」，
// 這個頻道之後就再也不能申請，所以副本結束時要在這裡清掉。
function resetEvent() {
    em.setProperty("state", "0");
    em.setProperty("leader", "true");
    var squad = em.getChannelServer().getMapleSquad("horntail");
    if (squad != null) {
        squad.clear();
    }
}
function playerEntry(eim, player) {
    var map = eim.getMapFactory().getMap(240060000);
    player.changeMap(map, map.getPortal(0));
}

function changedMap(eim, player, mapid) {
    switch (mapid) {
    case 240060000:
    case 240060100:
    case 240060200:
        return;
    }
    playerExit(eim, player);
}

function playerDisconnected(eim, player) {
    playerExit(eim, player);
    return 0;
}

function scheduledTimeout(eim) {
    eim.disposeIfPlayerBelow(100, 240050400);
    resetEvent();
}

function playerExit(eim, player) {
    eim.unregisterPlayer(player);

    if (eim.disposeIfPlayerBelow(0, 0)) {
        resetEvent();
    }
}

function monsterValue(eim, mobId) {
    return 1;
}

function allMonstersDead(eim) {}

function playerRevive(eim, player) {
    return false;
}

function clearPQ(eim) {}
function leftParty(eim, player) {}
function disbandParty(eim) {}
function playerDead(eim, player) {}
function cancelSchedule() {}