/*
 少林妖僧 -- 入口NPC
 
 */

function start() {
    if (cm.getEventManager("shaoling") == null) { // 事件沒有加入 tms.Events
        cm.sendOk("妖僧暫時關閉...");
        cm.dispose();
        return;
    }
    status = -1;
    action(1, 0, 0);
}

function action(mode, type, selection) {
    if (mode == -1) {
        cm.dispose();
    } else {
        if (status >= 0 && mode == 0) {
            cm.dispose();
            return;
        }
        if (mode == 1)
            status++;
        else
            status--;
        if (status == 0) {
            cm.sendSimple("#b親愛的 #k#h  ##e\r\n#b是否要挑戰武林妖僧副本??#k \r\n#L0##r我要挑戰武林妖僧#k#l");
        } else if (status == 1) {
            if (selection == 0) {
                var pt = cm.getParty();
                if ( cm.getQuestStatus(8534) != 2 ) {
                    cm.sendOk("你似乎不夠資格挑戰武林妖僧！");
                    cm.dispose();
                } else if (cm.getParty() == null) {
                    cm.sendOk("請組隊再來找我....");
                    cm.dispose();
                } else if (!cm.isLeader()) {
                    cm.sendOk("請叫你的隊長來找我!");
                    cm.dispose();
                } else if (pt.getMembers().size() < 3) {
                    cm.sendOk("需要 3 人以上的組隊才能進入！");
                    cm.dispose();
                } else {
                    var party = cm.getParty().getMembers();
                    var mapId = cm.getMapId();
                    var next = true;
                    var inMap = 0;

                    var it = party.iterator();
                    while (it.hasNext()) {
                        var cPlayer = it.next();
                        if ((cPlayer.getLevel() < 50 || cPlayer.getLevel() > 80) && cPlayer.getJobId() != 900) {
                            next = false;
                        }
                        if (cPlayer.getMapid() == mapId) {
                            inMap += (cPlayer.getJobId() == 900 ? 3 : 1);
                        }
                    }
                    if (inMap < 3) {
                        cm.sendOk("需要 3 人以上的隊員都在這裡才能進入！");
                    } else if (next) {
                        var em = cm.getEventManager("shaoling");
                        if (em == null) {
                            cm.sendOk("當前副本有問題，請聯絡管理員....");
                        } else {
                            var eim_ = em.getInstance("shaoling");
                            if (eim_ != null && eim_.getPlayerCount() <= 0) {
                                eim_.disposeIfPlayerBelow(0, 0);
                                em.setProperty("state", "0");
                            }
                            var prop = em.getProperty("state");
                            if ((prop == null || prop.equals("0")) && cm.getPlayerCount(702060000) == 0) {
                                em.startInstance(cm.getParty(), cm.getMap());
                            } else {
                                cm.sendOk("裡面已經有人在挑戰...");
                            }
                        }
                    } else {
                        cm.sendOk("隊伍裡有人等級未滿 #r50#k 級或超過 #r80#k 級。");
                    }
                }
                cm.dispose();
            }
        }
    }
}