/*
 * 任務 2238「紙條的主人是？」與 2245「前往崔斯坦的墳墓」的單人副本。
 * 每個玩家一份 910520000，打倒不知名的小巴洛古 (9300326) 後崔斯坦的靈魂 (1061015) 出現，
 * 跟他說話就能完成 2238。WZ 裡這張地圖的怪 mobTime 是 -1，伺服器不會自己生成，所以由這裡生成在 WZ 的位置。
 * 要在 tms.Events 裡列出才會載入。
 */

var instanceId = 0;

function init() {
}

function setup() {
    instanceId++;
    var eim = em.newInstance("BalrogQuest" + instanceId);
    var map = eim.createInstanceMap(910520000);
    map.spawnMonsterOnGroundBelow(em.getMonster(9300326), new java.awt.Point(247, 172));
    eim.startEventTimer(600000); // 10 min
    return eim;
}

function playerEntry(eim, player) {
    var map = eim.getMapInstance(0);
    player.changeMap(map, map.getPortal(0));
}

function changedMap(eim, player, mapid) {
    if (mapid != 910520000) {
        eim.unregisterPlayer(player);
        eim.disposeIfPlayerBelow(0, 0);
    }
}

function scheduledTimeout(eim) {
    eim.disposeIfPlayerBelow(100, 105100100);
}

function playerExit(eim, player) {
    eim.unregisterPlayer(player);
    eim.disposeIfPlayerBelow(0, 0);
}

function playerDisconnected(eim, player) {
    return 0;
}

function playerRevive(eim, player) {
    return false;
}

function monsterValue(eim, mobId) {
    if (mobId == 9300326) {
        eim.getMapInstance(0).spawnNpc(1061015, new java.awt.Point(0, 115));
    }
    return 1;
}

function allMonstersDead(eim) {}

function playerDead(eim, player) {}

function leftParty(eim, player) {}

function disbandParty(eim) {}

function clearPQ(eim) {}

function cancelSchedule() {}
