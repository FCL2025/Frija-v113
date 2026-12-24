
function init() {
    em.setProperty("state", "0");
    em.setProperty("noEntry", "false");
}

function setup(eim) {
    em.setProperty("state", "1");
    var eim = em.newInstance("DollHouse");
    em.setProperty("noEntry", "true"); // NPC 2040002 用它判斷裡面有沒有人，一次只能進去一個
    var map = eim.setInstanceMap(922000010);
    map.resetFully(); // 打破的玩偶不會自己重生，不重置的話下一個人找不到鐘擺
    map.shuffleReactors();
    eim.startEventTimer(600000);
    return eim;
}

function playerEntry(eim, player) {
    var map = em.getMapFactory().getMap(922000010);
    player.changeMap(map, map.getPortal(0));
}

function changedMap(eim, player, mapid) {
    if (mapid == 922000010) {
        return;
    }
    eim.unregisterPlayer(player);
    finish(eim);
}

function playerExit(eim, player) {
    clear(eim);
}

function scheduledTimeout(eim) {
    clear(eim);
}

function playerDisconnected(eim, player) {
    player.getMap().removePlayer(player);
    player.setMap(em.getChannelServer().getMapFactory().getMap(221024400));
    eim.unregisterPlayer(player);
    finish(eim);
    return 0;
}

function clear(eim) {
    var map = eim.getChannelServer().getMapFactory().getMap(221024400);
    if( eim.getPlayers().size() != 0) {
        try {
            var player = eim.getPlayers().get(0);
            eim.unregisterPlayer(player);
            player.changeMap(map, map.getPortal(0));
        } catch (e) {
        }
    }
    finish(eim);
}

function finish(eim) {
    em.setProperty("state", "0");
    em.setProperty("noEntry", "false");
    eim.dispose();
}

function monsterValue(eim, mobId) {
    return 1;
}

function playerRevive(eim, player) {
    return false;
}

function playerDead(eim, player) {}

function allMonstersDead(eim) {}

function leftParty(eim, player) {}

function disbandParty(eim) {}

function clearPQ(eim) {}

function cancelSchedule() {
}
